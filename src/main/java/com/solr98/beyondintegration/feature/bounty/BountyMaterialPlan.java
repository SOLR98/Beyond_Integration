package com.solr98.beyondintegration.feature.bounty;

import com.wintercogs.beyonddimensions.api.dimensionnet.DimensionsNet;
import com.wintercogs.beyonddimensions.api.storage.key.IStackKey;
import com.wintercogs.beyonddimensions.api.storage.key.KeyAmount;
import com.wintercogs.beyonddimensions.api.storage.key.impl.ItemStackKey;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * 「先规划、再扣除、失败整体回滚」的取材计划（背包槽位 + 一个或多个 BD 网络）。
 *
 * <p>流程：
 * <ol>
 *   <li>{@link #collectFromHandler} / {@link #collectFromNetworks} 只做<b>模拟</b>
 *       （{@code simulate=true}），把「从哪儿取多少」记进计划，不动真物品；</li>
 *   <li>{@link #consume} 先把整份计划复验一遍，再统一真正扣除；</li>
 *   <li>任何一步对不上就 {@link #rollback}：按相反顺序塞回原槽位 / 原网络，
 *       塞不下的交给 {@code overflow} 回调（原语义：还给玩家）。</li>
 * </ol>
 *
 * <p>计划里每条网络来源都记住<b>它属于哪个网络</b>，因此支持玩家有多个网络时
 * 依次取材，回滚也回各自的网络。
 */
public final class BountyMaterialPlan {

    private static final Logger LOGGER = LoggerFactory.getLogger("BeyondIntegration/Bounty");

    /** handler → (槽位 → 计划抽取的栈)。用 LinkedHashMap 保证回滚顺序稳定。 */
    private final Map<IItemHandler, Map<Integer, ItemStack>> handlerParts = new LinkedHashMap<>();
    /** BD 网络侧的计划（按「网络 + 键」聚合，不按槽位）。 */
    private final List<NetworkPart> networkParts = new ArrayList<>();

    /** 一次网络取材计划。 */
    public record NetworkPart(DimensionsNet net, ItemStackKey key, long amount) {
    }

    /** {@link KeyAmount} → 展示/匹配用的 {@link ItemStack}（只取物品类的键）。 */
    public static ItemStack stackOf(KeyAmount entry) {
        if (entry == null || entry.isEmpty()) {
            return ItemStack.EMPTY;
        }
        IStackKey<?> key = entry.key();
        if (key instanceof ItemStackKey itemKey) {
            ItemStack stack = itemKey.getReadOnlyStack();
            return stack == null ? ItemStack.EMPTY : stack;
        }
        return ItemStack.EMPTY;
    }

    // ------------------------------------------------------------------
    // 1) 规划
    // ------------------------------------------------------------------

    /** 从容器里规划出最多 {@code amount} 个匹配物品，返回实际能拿到的数量。 */
    public int collectFromHandler(Predicate<ItemStack> match, IItemHandler handler, int amount) {
        if (handler == null || amount <= 0) {
            return 0;
        }
        Map<Integer, ItemStack> plan = handlerParts.computeIfAbsent(handler, h -> new LinkedHashMap<>());
        int taken = 0;
        for (int slot = 0; slot < handler.getSlots() && taken < amount; slot++) {
            ItemStack inSlot = handler.getStackInSlot(slot).copy();
            if (!match.test(inSlot)) {
                continue;
            }
            ItemStack already = plan.get(slot);
            // 同一槽位只规划同一种物品；内容被改过就跳过，避免计划失真
            if (already != null && !ItemStack.isSameItemSameTags(inSlot, already)) {
                continue;
            }
            int planned = already == null ? 0 : already.getCount();
            int want = Math.min(amount - taken, Math.max(0, inSlot.getCount() - planned));
            if (want <= 0) {
                continue;
            }
            // 用 handler 自己的规则做一次模拟抽取，确认真能拿出来
            ItemStack simulated = handler.extractItem(slot, planned + want, true);
            if (!ItemStack.isSameItemSameTags(inSlot, simulated)) {
                continue;
            }
            int actual = Math.max(0, Math.min(planned + want, simulated.getCount()) - planned);
            if (actual <= 0) {
                continue;
            }
            plan.put(slot, inSlot.copyWithCount(planned + actual));
            taken += actual;
        }
        return taken;
    }

    /** 从单个 BD 网络里规划取材（{@link #collectFromNetworks} 的单网络重载）。 */
    public int collectFromNetwork(Predicate<ItemStack> match, DimensionsNet network, int amount) {
        return network == null ? 0 : collectFromNetworks(match, List.of(network), amount);
    }

    /**
     * 依次从多个 BD 网络里规划出最多 {@code amount} 个匹配物品。
     *
     * <p>网络顺序即取材优先级（主网络在前，其余按 BD 返回顺序）；一个网络不够就继续下一个。
     *
     * @return 实际能拿到的数量
     */
    public int collectFromNetworks(Predicate<ItemStack> match, List<DimensionsNet> networks, int amount) {
        if (networks == null || networks.isEmpty() || amount <= 0) {
            return 0;
        }
        int taken = 0;
        for (DimensionsNet network : networks) {
            if (taken >= amount) {
                break;
            }
            // 先快照，避免遍历时网络内容变动导致 ConcurrentModificationException
            for (KeyAmount entry : BountyNetworkSource.snapshot(network)) {
                if (taken >= amount) {
                    break;
                }
                if (entry == null || entry.isEmpty()) {
                    continue;
                }
                if (!(entry.key() instanceof ItemStackKey key)) {
                    continue;
                }
                ItemStack stack = stackOf(entry);
                if (stack.isEmpty() || !match.test(stack)) {
                    continue;
                }
                NetworkPart already = findPart(network, stack);
                long planned = already == null ? 0L : already.amount();
                long available = entry.amount() - planned;
                if (available <= 0) {
                    continue;
                }
                long want = Math.min(amount - taken, available);
                // 模拟抽取，确认该网络当前真的能给出这么多
                KeyAmount simulated = network.getUnifiedStorage().extract(key, planned + want, true, false);
                long actual = Math.max(0L, Math.min(planned + want, simulated.amount()) - planned);
                if (actual <= 0) {
                    continue;
                }
                if (already == null) {
                    networkParts.add(new NetworkPart(network, key, actual));
                } else {
                    networkParts.set(networkParts.indexOf(already),
                            new NetworkPart(network, key, planned + actual));
                }
                taken += (int) actual;
            }
        }
        return taken;
    }

    /** 在计划里找同一网络下同一物品的已规划条目。 */
    private NetworkPart findPart(DimensionsNet network, ItemStack stack) {
        for (NetworkPart part : networkParts) {
            if (part.net() != network) {
                continue;
            }
            ItemStack planned = part.key().getReadOnlyStack();
            if (planned != null && ItemStack.isSameItemSameTags(planned, stack)) {
                return part;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------
    // 2) 提交
    // ------------------------------------------------------------------

    /**
     * 真正扣除计划中的物品；任何一步不匹配都会整体回滚。
     *
     * @param overflow 回滚时塞不回原处的东西交给它（一般还给玩家）
     * @return 是否全部扣除成功
     */
    public boolean consume(Consumer<ItemStack> overflow) {
        List<Withdrawal> withdrawals = new ArrayList<>();
        boolean committed = false;
        try {
            // 2.1 复验：背包侧仍可抽出
            for (Map.Entry<IItemHandler, Map<Integer, ItemStack>> handlerEntry : handlerParts.entrySet()) {
                IItemHandler handler = handlerEntry.getKey();
                for (Map.Entry<Integer, ItemStack> slotEntry : handlerEntry.getValue().entrySet()) {
                    ItemStack planned = slotEntry.getValue();
                    if (!exactlyMatches(planned, handler.extractItem(slotEntry.getKey(), planned.getCount(), true))) {
                        return false;
                    }
                }
            }
            // 2.2 复验：网络侧仍可抽出
            for (NetworkPart part : networkParts) {
                if (part.net() == null || part.net().getUnifiedStorage() == null) {
                    return false;
                }
                KeyAmount simulated = part.net().getUnifiedStorage()
                        .extract(part.key(), part.amount(), true, false);
                if (simulated.amount() < part.amount()) {
                    return false;
                }
            }
            // 2.3 真正扣背包
            for (Map.Entry<IItemHandler, Map<Integer, ItemStack>> handlerEntry : handlerParts.entrySet()) {
                IItemHandler handler = handlerEntry.getKey();
                for (Map.Entry<Integer, ItemStack> slotEntry : handlerEntry.getValue().entrySet()) {
                    ItemStack planned = slotEntry.getValue();
                    ItemStack got = handler.extractItem(slotEntry.getKey(), planned.getCount(), false);
                    if (!got.isEmpty()) {
                        withdrawals.add(Withdrawal.ofHandler(handler, slotEntry.getKey(), got.copy()));
                    }
                    if (!exactlyMatches(planned, got)) {
                        return false;
                    }
                }
            }
            // 2.4 真正扣网络
            for (NetworkPart part : networkParts) {
                KeyAmount got = part.net().getUnifiedStorage()
                        .extract(part.key(), part.amount(), false, false);
                if (!got.isEmpty()) {
                    withdrawals.add(Withdrawal.ofNetwork(part.net(), part.key(), got));
                }
                if (got.amount() < part.amount()) {
                    return false;
                }
            }
            committed = true;
            return true;
        } catch (Exception e) {
            LOGGER.error("悬赏取材扣除失败", e);
            return false;
        } finally {
            // 没走到 committed 就说明中途失败/异常 → 全部退回
            if (!committed) {
                rollback(withdrawals, overflow);
            }
        }
    }

    /**
     * 逆序回滚：优先塞回原槽位，塞不下就堆叠进同一 handler，再不行插回原网络，
     * 最后仍剩下的交给 {@code overflow} 回调。
     */
    private void rollback(List<Withdrawal> withdrawals, Consumer<ItemStack> overflow) {
        for (int i = withdrawals.size() - 1; i >= 0; i--) {
            Withdrawal withdrawal = withdrawals.get(i);
            try {
                if (withdrawal.handler() != null) {
                    ItemStack remainder = withdrawal.handler().insertItem(withdrawal.slot(), withdrawal.stack(), false);
                    if (!remainder.isEmpty()) {
                        remainder = ItemHandlerHelper.insertItemStacked(withdrawal.handler(), remainder, false);
                    }
                    pushBack(remainder, overflow);
                } else if (withdrawal.net() != null && withdrawal.key() != null) {
                    KeyAmount remainder = withdrawal.net().getUnifiedStorage()
                            .insert(withdrawal.key(), withdrawal.stack().getCount(), false);
                    if (!remainder.isEmpty()) {
                        pushBack(withdrawal.stack().copyWithCount((int) remainder.amount()), overflow);
                    }
                } else {
                    pushBack(withdrawal.stack(), overflow);
                }
            } catch (Exception e) {
                LOGGER.error("悬赏取材回滚失败，材料转交玩家", e);
                pushBack(withdrawal.stack(), overflow);
            }
        }
        withdrawals.clear();
    }

    private static void pushBack(ItemStack stack, Consumer<ItemStack> overflow) {
        if (stack != null && !stack.isEmpty()) {
            overflow.accept(stack);
        }
    }

    /** 计划值与实际值必须「同物品同 NBT 且数量一致」。 */
    private static boolean exactlyMatches(ItemStack planned, ItemStack actual) {
        return planned.getCount() == actual.getCount() && ItemStack.isSameItemSameTags(planned, actual);
    }

    /**
     * 一次实际扣除的记录，用于回滚。
     * handler 为 null 表示来源是 BD 网络，此时 {@code net + key} 指明退回哪个网络哪个键。
     */
    public record Withdrawal(IItemHandler handler, int slot, ItemStack stack,
                             DimensionsNet net, ItemStackKey key) {

        /** 背包槽位扣除。 */
        public static Withdrawal ofHandler(IItemHandler handler, int slot, ItemStack stack) {
            return new Withdrawal(handler, slot, stack, null, null);
        }

        /** BD 网络扣除。 */
        public static Withdrawal ofNetwork(DimensionsNet net, ItemStackKey key, KeyAmount got) {
            return new Withdrawal(null, -1, stackOf(got), net, key);
        }
    }
}
