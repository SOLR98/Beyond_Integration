package com.solr98.beyondintegration.feature.bounty;

import com.wintercogs.beyonddimensions.api.dimensionnet.DimensionsNet;
import com.wintercogs.beyonddimensions.api.storage.key.KeyAmount;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * BD（Beyond Dimensions）维度网络的只读访问层：取玩家的<b>主网络</b>、校验权限、统计物品数量。
 *
 * <p><b>取材范围仅限主网络</b>：{@link DimensionsNet#getPrimaryNetFromPlayer} 返回玩家在 BD
 * 主网络切换界面/快捷键里选定的那个网络；只有显式设置过才有值
 * （BD 内部是 {@code PlayerNetIndex} 的 primary 索引，默认 {@code NO_PRIMARY_NET = -1}）。
 * 玩家没设过主网络时返回 {@code null}，本联动即跳过、退回原生逻辑，不会跨网络拼凑材料。
 *
 * <p>若将来需要“主网络不够再找其它网络”，再改回 {@code getAllNetFromPlayer} 遍历即可。
 */
public final class BountyNetworkSource {

    private BountyNetworkSource() {
    }

    /** 玩家的主网络；没设置、BD 未加载或异常时返回 null。 */
    public static DimensionsNet primaryNet(ServerPlayer player) {
        if (player == null) {
            return null;
        }
        try {
            return DimensionsNet.getPrimaryNetFromPlayer(player);
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * 玩家是否有权从该网络取物：网络主 / 管理员 / 成员。
     *
     * <p>BD 的 {@code UnifiedStorage.extract} 本身不做权限判断，权限只在 GUI 层校验，
     * 所以服务端联动必须自己把这一关补上，否则等于绕过 BD 的成员系统。
     */
    public static boolean mayExtract(DimensionsNet net, ServerPlayer player) {
        if (net == null || player == null) {
            return false;
        }
        try {
            if (net.isOwner(player) || net.isManager(player)) {
                return true;
            }
            Set<java.util.UUID> members = net.getPlayers();
            return members != null && members.contains(player.getUUID());
        } catch (Throwable t) {
            return false;
        }
    }

    /** 主网络里满足条件（按 {@link ItemStack} 语义匹配）的物品总数。 */
    public static long count(DimensionsNet net, Predicate<ItemStack> match) {
        if (net == null) {
            return 0L;
        }
        long total = 0L;
        for (KeyAmount entry : snapshot(net)) {
            if (entry == null || entry.isEmpty()) {
                continue;
            }
            ItemStack stack = BountyMaterialPlan.stackOf(entry);
            if (stack.isEmpty() || !match.test(stack)) {
                continue;
            }
            total += entry.amount();
        }
        return total;
    }

    /** 取一份网络内容快照；异常时返回空表（联动退化为「不改动」）。 */
    public static List<KeyAmount> snapshot(DimensionsNet net) {
        if (net == null) {
            return List.of();
        }
        try {
            List<KeyAmount> storage = net.getUnifiedStorage().getStorage();
            return storage == null ? List.of() : List.copyOf(storage);
        } catch (Throwable t) {
            return List.of();
        }
    }
}
