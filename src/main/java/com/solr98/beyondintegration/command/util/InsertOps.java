package com.solr98.beyondintegration.command.util;

import com.mojang.brigadier.context.CommandContext;
import com.solr98.beyondintegration.command.CommandLang;
import com.wintercogs.beyonddimensions.api.dimensionnet.DimensionsNet;
import com.wintercogs.beyonddimensions.api.storage.key.KeyAmount;
import com.wintercogs.beyonddimensions.api.storage.key.impl.ItemStackKey;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * 命令侧的通用插入操作：把一个现成的 {@link ItemStack} 插入网络。
 * <p>供通用物品命令与模块命令（如 TACZ 弹药/配件）共用，避免各命令类复制同一段
 * 「权限 → 解析网络 → 预检容量 → 插入 → 提示」逻辑。
 */
public final class InsertOps {

    private InsertOps() {
    }

    /** 插入到执行者主网络（netId 缺省）。 */
    public static int insertItemDefault(CommandContext<CommandSourceStack> ctx, ItemStack itemStack, long count) {
        CommandSourceStack source = ctx.getSource();

        if (!PermissionChecker.checkOpPermission(source)) {
            return 0;
        }

        ServerPlayer executor = source.getPlayer();
        if (executor == null) {
            source.sendFailure(OutputFormatter.createError("error.player_required"));
            return 0;
        }

        DimensionsNet primaryNet = DimensionsNet.getPrimaryNetFromPlayer(executor);
        if (primaryNet == null) {
            source.sendFailure(OutputFormatter.createError("error.not_in_network"));
            return 0;
        }

        return insertItemInternal(source, primaryNet, primaryNet.getId(), itemStack, count);
    }

    /** 插入到指定网络。 */
    public static int insertItem(CommandContext<CommandSourceStack> ctx, int netId,
                                 ItemStack itemStack, long count) {
        CommandSourceStack source = ctx.getSource();

        if (!PermissionChecker.checkOpPermission(source)) {
            return 0;
        }

        DimensionsNet net = PermissionChecker.checkNetworkExists(source, netId);
        if (net == null) {
            return 0;
        }

        return insertItemInternal(source, net, netId, itemStack, count);
    }

    /** 内部：容量预检 + 插入 + 提示。 */
    public static int insertItemInternal(CommandSourceStack source, DimensionsNet net,
                                         int netId, ItemStack itemStack, long count) {
        if (!PermissionChecker.checkAmountPositive(source, count)) {
            return 0;
        }

        ItemStackKey itemKey = new ItemStackKey(itemStack.copyWithCount(1));

        if (!NetworkUtils.hasEnoughStorageForItem(net, itemKey, count)) {
            source.sendFailure(OutputFormatter.createError("error.insufficient_storage"));
            return 0;
        }

        KeyAmount remaining = net.getUnifiedStorage().insert(itemKey, count, false);
        if (remaining.amount() > 0) {
            source.sendFailure(OutputFormatter.createError("error.insert_failed", remaining.amount()));
            return 0;
        }

        net.setDirty();

        String itemName = itemStack.getHoverName().getString();
        source.sendSuccess(() -> Component.literal(
                CommandLang.get("network.insert.item.success", count, itemName, netId)
        ), false);

        return 1;
    }
}
