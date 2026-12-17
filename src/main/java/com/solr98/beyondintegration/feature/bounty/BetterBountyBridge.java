package com.solr98.beyondintegration.feature.bounty;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.items.IItemHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

/**
 * 与「更好的悬赏令」（betterbounty）共存时的 BD 取材入口。
 *
 * <p>betterbounty 会整段接管 {@code BountyData#tryCashIn}，改用自己那套
 * 「玩家背包 → 背包内容器 → 方块容器 → RS 网络」的取材逻辑，所以 Bountiful 那一层的
 * {@link BountyCashIn} 必须让位。为了让「装了 betterbounty 也能从 BD 取材料」，这里
 * 注入它的取材方法 {@code BountyLogic#checkAndConsumeAll(...)} 的 HEAD：
 *
 * <ul>
 *   <li>它的背包类来源够用 → 不接手，它自己的流程（含 RS 网络）照常跑；</li>
 *   <li>它的来源不够、而 BD 主网络能补齐差额 → 由我们扣除，方法直接返回 true，
 *       它随后的发奖 / 消耗悬赏令流程不受影响；</li>
 *   <li>BD 也补不齐 → 不接手，仍然由它自己报缺失。</li>
 * </ul>
 *
 * <p>为了**不把 betterbounty 变成 BI 的编译期依赖**，这里全部走反射访问它的
 * {@code BountyRequirement}（字段与内部实现见 betterbounty 1.1 的 javap：
 * {@code id / type / content / amount / current} 均为 public final）。
 * betterbounty 未加载时本类不会被加载（{@code MixinPlugin} 已按 modId 把关）。
 */
public final class BetterBountyBridge {

    private static final Logger LOGGER = LoggerFactory.getLogger("BeyondIntegration/Bounty");

    /** betterbounty 的需求类全名（内部类，$ 分隔）。 */
    private static final String REQUIREMENT_CLASS = "com.ybm.betterbounty.BountyLogic$BountyRequirement";

    private static Field fieldId;
    private static Field fieldType;
    private static Field fieldContent;
    private static Field fieldAmount;
    private static Field fieldCurrent;
    private static boolean reflectionReady;

    private BetterBountyBridge() {
    }

    /**
     * 尝试用 BD 网络补齐 betterbounty 这一轮缺失的材料。
     *
     * @param requirements betterbounty 的 {@code List<BountyRequirement>}
     * @param container    本次右键的方块容器（可能为 null）
     * @return true 表示材料已由我们补齐并扣除（调用方应取消 betterbounty 原方法并返回 true）
     */
    public static boolean trySupply(ServerPlayer player, List<?> requirements, IItemHandler container) {
        if (!net.minecraftforge.fml.ModList.get().isLoaded(BountyCashIn.BETTERBOUNTY_MOD_ID)) {
            return false;
        }
        if (requirements == null || requirements.isEmpty()) {
            return false;
        }
        if (!ensureReflection()) {
            return false;
        }
        try {
            List<BountyObjective> itemObjectives = new ArrayList<>();
            for (Object raw : requirements) {
                if (raw == null) {
                    continue;
                }
                Object type = fieldType.get(raw);
                String typeName = type == null ? "" : type.toString();
                int amount = fieldAmount.getInt(raw);
                int current = fieldCurrent.getInt(raw);
                if (!"ITEM".equals(typeName) && !"ITEM_TAG".equals(typeName)) {
                    // CRITERIA / 其它：只看进度；没完成就不该由我们接手
                    if (current < amount) {
                        return false;
                    }
                    continue;
                }
                Object id = fieldId.get(raw);
                Object content = fieldContent.get(raw);
                BountyObjective.Kind kind = "ITEM_TAG".equals(typeName)
                        ? BountyObjective.Kind.ITEM_TAG
                        : BountyObjective.Kind.ITEM;
                itemObjectives.add(new BountyObjective(
                        id == null ? "" : id.toString(),
                        kind,
                        content == null ? "" : content.toString(),
                        amount,
                        current));
            }
            if (itemObjectives.isEmpty()) {
                LOGGER.debug("betterbounty 桥接：{} 条需求里没有物品类目标，不接管", requirements.size());
                return false;
            }
            LOGGER.debug("betterbounty 桥接：反射到 {} 条需求，转成物品目标 {} 条", requirements.size(), itemObjectives.size());
            return BountyCashIn.supply(player, itemObjectives, container);
        } catch (Throwable t) {
            LOGGER.warn("betterbounty 取材链路的 BD 补充失败，退回其原逻辑", t);
            return false;
        }
    }

    /** 懒加载反射句柄；betterbounty 版本不匹配时安静失败。 */
    private static boolean ensureReflection() {
        if (reflectionReady) {
            return true;
        }
        try {
            Class<?> requirement = Class.forName(REQUIREMENT_CLASS);
            fieldId = requirement.getField("id");
            fieldType = requirement.getField("type");
            fieldContent = requirement.getField("content");
            fieldAmount = requirement.getField("amount");
            fieldCurrent = requirement.getField("current");
            reflectionReady = true;
            return true;
        } catch (Throwable t) {
            LOGGER.warn("无法反射 betterbounty 的 BountyRequirement（版本不匹配？），本联动跳过", t);
            return false;
        }
    }
}
