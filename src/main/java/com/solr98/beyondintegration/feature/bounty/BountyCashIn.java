package com.solr98.beyondintegration.feature.bounty;

import com.solr98.beyondintegration.mixin.bounty.BountyDataAccessor;
import com.wintercogs.beyonddimensions.api.dimensionnet.DimensionsNet;
import io.ejekta.bountiful.bounty.BountyData;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.wrapper.InvWrapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * Bountiful 悬赏提交的 BD 网络取材联动（1.20.1 / Forge）。
 *
 * <p>Bountiful 原生 {@code BountyData#tryCashIn} 只会从玩家背包扣物品。这里在它之前接管：
 * 背包（含背包里的容器类物品，例如精妙背包）不够时，差额从玩家的
 * <b>BD 维度网络</b>主网络里取，取齐后一次性扣除；取不齐就<b>原封不动</b>退回，
 * 让 Bountiful 自己提示缺失——不改变原生行为。
 *
 * <p>取材优先级：主背包 36 格 → 背包内带物品容器能力的物品 → （可选）右键的方块容器 → BD 主网络。
 * 整条链路遵循「先模拟、再复验、统一扣除、失败回滚」。
 *
 * <p>装了 betterbounty 时本入口让位（它的 Mixin 会整段接管 {@code tryCashIn}），
 * 改由 {@link BetterBountyBridge} 在它的取材链路上补 BD 来源，两者不会同时扣材料。
 */
public final class BountyCashIn {

    private static final Logger LOGGER = LoggerFactory.getLogger("BeyondIntegration/Bounty");

    /** 主背包格数（不含盔甲与副手）。 */
    private static final int MAIN_INVENTORY_SLOTS = 36;

    /**
     * 更好的悬赏令（betterbounty）的 modId。
     *
     * <p>它有自己的 {@code tryCashIn} Mixin，Bountiful 这一层的入口必须让位，
     * 否则两处同时 cancel 会互相打架；BD 取材改由 {@link BetterBountyBridge} 接进它的流程。
     */
    public static final String BETTERBOUNTY_MOD_ID = "betterbounty";

    private BountyCashIn() {
    }

    /**
     * 尝试接管一次悬赏提交（Bountiful 原生路径）。
     *
     * @return true 表示已经完成提交（调用方应取消原方法并返回 true）；
     *         false 表示不介入，让 Bountiful 原逻辑继续执行。
     */
    public static boolean tryTakeOver(ServerPlayer player, ItemStack bounty, BountyData data) {
        // betterbounty 在场时让位：它整段接管 tryCashIn，BD 取材由 BetterBountyBridge 负责
        if (net.minecraftforge.fml.ModList.get().isLoaded(BETTERBOUNTY_MOD_ID)) {
            return false;
        }
        List<BountyObjective> objectives = BountyObjectives.parse(bounty);
        if (objectives.isEmpty()) {
            // 只在悬赏物品上触发，低频；打 INFO 便于在 latest.log 里判断“需求到底有没有解析出来”
            LOGGER.info("悬赏取材：需求解析为空（NBT {} 缺失或格式不符），不接管", BountyObjectives.BOUNTY_DATA_KEY);
            return false;
        }
        LOGGER.debug("悬赏取材：解析到 {} 条需求（{}）", objectives.size(),
                objectives.stream().map(o -> o.content() + "×" + o.amount()).toList());
        // CRITERIA/其它非物品目标未完成时不该由我们接手（原生会给出提示）
        for (BountyObjective objective : objectives) {
            if (!objective.consumesItems() && !objective.isCriteriaComplete()) {
                return false;
            }
        }
        List<BountyObjective> itemObjectives = objectives.stream()
                .filter(BountyObjective::consumesItems)
                .toList();
        if (itemObjectives.isEmpty()) {
            return false;
        }

        if (!supply(player, itemObjectives, null)) {
            return false;
        }

        // 发奖 + 消耗悬赏令（与原生语义一致）
        try {
            // BountyData 是 final 类，直接强转成接口在编译期不合法，故经 Object 中转
            ((BountyDataAccessor) (Object) data).bi$rewardPlayer(player);
        } catch (Throwable t) {
            LOGGER.error("领取悬赏奖励失败", t);
        }
        bounty.shrink(bounty.getMaxStackSize());
        player.sendSystemMessage(Component.literal("提交成功！材料已从维度网络补足。"));
        return true;
    }

    /**
     * 按「主背包 → 背包内容器 → 可选方块容器 → BD 主网络」补齐并扣除这些物品需求。
     *
     * <p><b>只使用主网络</b>（{@code DimensionsNet.getPrimaryNetFromPlayer}）：玩家在 BD 的主网络
     * 切换界面/快捷键里选定哪个网络，取材就只走哪个，不跨网络拼凑。
     * 没设主网络时 {@code getPrimaryNetFromPlayer} 返回 null，本联动会直接跳过（退回原生逻辑）。
     *
     * <p>只有在「背包类来源不足、且主网络能补齐差额」时才真正扣东西；
     * 其余情况一律不改动世界状态并返回 false。
     *
     * @param container 可选的方块容器（只有 betterbounty 的右键容器入口会用到）
     * @return true 表示材料已全部扣除
     */
    public static boolean supply(ServerPlayer player, List<BountyObjective> itemObjectives, IItemHandler container) {
        if (itemObjectives == null || itemObjectives.isEmpty()) {
            return false;
        }
        DimensionsNet net = BountyNetworkSource.primaryNet(player);
        if (!BountyNetworkSource.mayExtract(net, player)) {
            LOGGER.debug("悬赏取材：玩家没有主网络或没有取材权限，跳过联动");
            return false;
        }

        IItemHandler mainInventory = new MainInventoryWrapper(player.getInventory());
        List<IItemHandler> nested = nestedHandlers(player);

        // 1) 只靠背包类来源就够 → 完全不介入，保持原有行为
        if (inventoryAloneSuffices(itemObjectives, mainInventory, nested, container)) {
            return false;
        }

        // 2) 建计划：背包优先，差额从主网络补
        BountyMaterialPlan plan = new BountyMaterialPlan();
        for (BountyObjective objective : itemObjectives) {
            int need = objective.amount();
            int got = 0;
            got += plan.collectFromHandler(objective::matches, mainInventory, need - got);
            for (IItemHandler handler : nested) {
                if (got >= need) {
                    break;
                }
                got += plan.collectFromHandler(objective::matches, handler, need - got);
            }
            if (got < need && container != null) {
                got += plan.collectFromHandler(objective::matches, container, need - got);
            }
            if (got < need) {
                got += plan.collectFromNetwork(objective::matches, net, need - got);
            }
            if (got < need) {
                // 主网络也补不齐：还给原逻辑提示缺失
                LOGGER.debug("悬赏取材：{} 仍差 {} 个（背包 + 主网络都不够）",
                        objective.content(), need - got);
                return false;
            }
        }

        // 3) 统一扣除，失败自动回滚
        if (!plan.consume(stack -> ItemHandlerHelper.giveItemToPlayer(player, stack))) {
            player.sendSystemMessage(Component.literal("悬赏材料扣除失败，已全部退回，请重试。"));
            return false;
        }
        LOGGER.debug("悬赏取材：已从主网络补足并扣除材料，目标 {} 条", itemObjectives.size());
        return true;
    }

    /** 仅统计背包类来源能否满足全部需求（不产生任何副作用）。 */
    private static boolean inventoryAloneSuffices(List<BountyObjective> objectives,
                                                  IItemHandler mainInventory,
                                                  List<IItemHandler> nested,
                                                  IItemHandler container) {
        for (BountyObjective objective : objectives) {
            int need = objective.amount();
            int have = countIn(mainInventory, objective, need);
            for (IItemHandler handler : nested) {
                if (have >= need) {
                    break;
                }
                have += countIn(handler, objective, need - have);
            }
            if (have < need && container != null) {
                have += countIn(container, objective, need - have);
            }
            if (have < need) {
                return false;
            }
        }
        return true;
    }

    /** 只读计数：最多统计到 {@code limit} 个。 */
    private static int countIn(IItemHandler handler, BountyObjective objective, int limit) {
        if (handler == null || limit <= 0) {
            return 0;
        }
        int count = 0;
        for (int slot = 0; slot < handler.getSlots() && count < limit; slot++) {
            ItemStack stack = handler.getStackInSlot(slot);
            if (objective.matches(stack)) {
                count += stack.getCount();
            }
        }
        return Math.min(count, limit);
    }

    /** 背包里带物品容器能力的物品（精妙背包、背包类容器等）。 */
    private static List<IItemHandler> nestedHandlers(ServerPlayer player) {
        List<IItemHandler> handlers = new ArrayList<>();
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < MAIN_INVENTORY_SLOTS; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.isEmpty()) {
                continue;
            }
            stack.getCapability(ForgeCapabilities.ITEM_HANDLER)
                    .resolve()
                    .ifPresent(handlers::add);
        }
        return handlers;
    }

    /** 把 {@link Inventory} 限制成「主背包 36 格」，避免把盔甲/副手算进取材范围。 */
    private static final class MainInventoryWrapper extends InvWrapper {

        private MainInventoryWrapper(Inventory inventory) {
            super(inventory);
        }

        @Override
        public int getSlots() {
            return MAIN_INVENTORY_SLOTS;
        }
    }
}
