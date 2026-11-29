package com.solr98.beyondintegration.command.tacz;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.solr98.beyondintegration.command.util.InsertOps;
import com.solr98.beyondintegration.command.util.OutputFormatter;
import com.solr98.beyondintegration.command.util.PermissionChecker;
import com.wintercogs.beyonddimensions.api.dimensionnet.DimensionsNet;
import com.wintercogs.beyonddimensions.api.storage.key.KeyAmount;
import com.wintercogs.beyonddimensions.api.storage.key.impl.ItemStackKey;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * TACZ 联动插入命令：按 ID 或全量插入弹药 / 配件。
 * <p>仅由命令注册入口在 {@code tacz} 已加载时挂载；类内部直接引用 TACZ API
 * （TimelessAPI / ModItems / IAttachment 构建器），因此未装 TACZ 时不应加载本类。
 */
public final class TaczInsertCommand {

    private TaczInsertCommand() {
    }

    /** 构建弹药插入子命令（{@code <literal> [all] [count] [netId]} 或 {@code <literal> <ammoId> [count] [netId]}）。 */
    public static LiteralArgumentBuilder<CommandSourceStack> buildAmmo(String literal) {
        return Commands.literal(literal)
            .then(Commands.literal("all")
                .executes(ctx -> executeInsertAllTaczAmmoDefault(ctx, 1))
                .then(Commands.argument("count", LongArgumentType.longArg(1, Long.MAX_VALUE))
                    .executes(ctx -> executeInsertAllTaczAmmoDefault(ctx,
                            LongArgumentType.getLong(ctx, "count")))
                    .then(Commands.argument("netId", IntegerArgumentType.integer(0, 9999))
                        .executes(ctx -> executeInsertAllTaczAmmo(ctx,
                                IntegerArgumentType.getInteger(ctx, "netId"),
                                LongArgumentType.getLong(ctx, "count"))))))
            .then(Commands.argument("ammoId", ResourceLocationArgument.id())
                .executes(ctx -> executeInsertTaczAmmoDefault(ctx,
                        ResourceLocationArgument.getId(ctx, "ammoId"), 1))
                .then(Commands.argument("count", LongArgumentType.longArg(1, Long.MAX_VALUE))
                    .executes(ctx -> executeInsertTaczAmmoDefault(ctx,
                            ResourceLocationArgument.getId(ctx, "ammoId"),
                            LongArgumentType.getLong(ctx, "count")))
                    .then(Commands.argument("netId", IntegerArgumentType.integer(0, 9999))
                        .executes(ctx -> executeInsertTaczAmmo(ctx,
                                IntegerArgumentType.getInteger(ctx, "netId"),
                                ResourceLocationArgument.getId(ctx, "ammoId"),
                                LongArgumentType.getLong(ctx, "count"))))));
    }

    /** 构建配件插入子命令（{@code <literal> [all] [count] [netId]} 或 {@code <literal> <attachmentId> [count] [netId]}）。 */
    public static LiteralArgumentBuilder<CommandSourceStack> buildAttachment(String literal) {
        return Commands.literal(literal)
            .then(Commands.literal("all")
                .executes(ctx -> executeInsertAllTaczAttachmentDefault(ctx, 1))
                .then(Commands.argument("count", LongArgumentType.longArg(1, Long.MAX_VALUE))
                    .executes(ctx -> executeInsertAllTaczAttachmentDefault(ctx,
                            LongArgumentType.getLong(ctx, "count")))
                    .then(Commands.argument("netId", IntegerArgumentType.integer(0, 9999))
                        .executes(ctx -> executeInsertAllTaczAttachment(ctx,
                                IntegerArgumentType.getInteger(ctx, "netId"),
                                LongArgumentType.getLong(ctx, "count"))))))
            .then(Commands.argument("attachmentId", ResourceLocationArgument.id())
                .executes(ctx -> executeInsertTaczAttachmentDefault(ctx,
                        ResourceLocationArgument.getId(ctx, "attachmentId"), 1))
                .then(Commands.argument("count", LongArgumentType.longArg(1, Long.MAX_VALUE))
                    .executes(ctx -> executeInsertTaczAttachmentDefault(ctx,
                            ResourceLocationArgument.getId(ctx, "attachmentId"),
                            LongArgumentType.getLong(ctx, "count")))
                    .then(Commands.argument("netId", IntegerArgumentType.integer(0, 9999))
                        .executes(ctx -> executeInsertTaczAttachment(ctx,
                                IntegerArgumentType.getInteger(ctx, "netId"),
                                ResourceLocationArgument.getId(ctx, "attachmentId"),
                                LongArgumentType.getLong(ctx, "count"))))));
    }

    private static int executeInsertTaczAmmoDefault(CommandContext<CommandSourceStack> ctx,
                                                    ResourceLocation ammoId, long count) {
        ItemStack stack = buildTaczAmmoStack(ammoId);
        if (stack.isEmpty()) {
            ctx.getSource().sendFailure(OutputFormatter.createError("error.tacz_ammo_unknown", ammoId.toString()));
            return 0;
        }
        return InsertOps.insertItemDefault(ctx, stack, count);
    }

    private static int executeInsertTaczAmmo(CommandContext<CommandSourceStack> ctx, int netId,
                                             ResourceLocation ammoId, long count) {
        ItemStack stack = buildTaczAmmoStack(ammoId);
        if (stack.isEmpty()) {
            ctx.getSource().sendFailure(OutputFormatter.createError("error.tacz_ammo_unknown", ammoId.toString()));
            return 0;
        }
        return InsertOps.insertItem(ctx, netId, stack, count);
    }

    private static int executeInsertTaczAttachmentDefault(CommandContext<CommandSourceStack> ctx,
                                                          ResourceLocation attachmentId, long count) {
        ItemStack stack = buildTaczAttachmentStack(attachmentId);
        if (stack.isEmpty()) {
            ctx.getSource().sendFailure(OutputFormatter.createError(
                    "error.tacz_attachment_unknown", attachmentId.toString()));
            return 0;
        }
        return InsertOps.insertItemDefault(ctx, stack, count);
    }

    private static int executeInsertTaczAttachment(CommandContext<CommandSourceStack> ctx, int netId,
                                                   ResourceLocation attachmentId, long count) {
        ItemStack stack = buildTaczAttachmentStack(attachmentId);
        if (stack.isEmpty()) {
            ctx.getSource().sendFailure(OutputFormatter.createError(
                    "error.tacz_attachment_unknown", attachmentId.toString()));
            return 0;
        }
        return InsertOps.insertItem(ctx, netId, stack, count);
    }

    /** 按弹药 ID 构造 {@code tacz:ammo} 物品（ID 不在索引中则返回空）。 */
    private static ItemStack buildTaczAmmoStack(ResourceLocation ammoId) {
        if (com.tacz.guns.api.TimelessAPI.getCommonAmmoIndex(ammoId).isEmpty()) return ItemStack.EMPTY;
        ItemStack stack = new ItemStack(com.tacz.guns.init.ModItems.AMMO.get());
        if (stack.getItem() instanceof com.tacz.guns.api.item.IAmmo iAmmo) {
            iAmmo.setAmmoId(stack, ammoId);
            return stack;
        }
        return ItemStack.EMPTY;
    }

    /** 按配件 ID 构造 {@code tacz:attachment} 物品（ID 不在索引中则返回空）。 */
    private static ItemStack buildTaczAttachmentStack(ResourceLocation attachmentId) {
        if (com.tacz.guns.api.TimelessAPI.getCommonAttachmentIndex(attachmentId).isEmpty()) {
            return ItemStack.EMPTY;
        }
        return com.tacz.guns.api.item.builder.AttachmentItemBuilder.create()
                .setId(attachmentId)
                .build();
    }

    private static int executeInsertAllTaczAmmoDefault(CommandContext<CommandSourceStack> ctx, long count) {
        CommandSourceStack source = ctx.getSource();
        ServerPlayer executor = source.getPlayer();
        if (executor == null) {
            source.sendFailure(OutputFormatter.createError("error.player_required"));
            return 0;
        }
        DimensionsNet net = DimensionsNet.getPrimaryNetFromPlayer(executor);
        if (net == null) {
            source.sendFailure(OutputFormatter.createError("error.not_in_network"));
            return 0;
        }
        return executeInsertAllTaczAmmoInternal(source, net, net.getId(), count);
    }

    private static int executeInsertAllTaczAmmo(CommandContext<CommandSourceStack> ctx, int netId, long count) {
        CommandSourceStack source = ctx.getSource();
        if (!PermissionChecker.checkOpPermission(source)) return 0;
        DimensionsNet net = PermissionChecker.checkNetworkExists(source, netId);
        if (net == null) return 0;
        return executeInsertAllTaczAmmoInternal(source, net, netId, count);
    }

    private static int executeInsertAllTaczAmmoInternal(CommandSourceStack source, DimensionsNet net,
                                                       int netId, long count) {
        int inserted = 0;
        int failed = 0;
        for (var entry : com.tacz.guns.api.TimelessAPI.getAllCommonAmmoIndex()) {
            ItemStack stack = buildTaczAmmoStack(entry.getKey());
            if (stack.isEmpty()) continue;
            KeyAmount remaining = net.getUnifiedStorage().insert(
                    new ItemStackKey(stack.copyWithCount(1)), count, false);
            if (remaining.amount() > 0L) failed++;
            else inserted++;
        }
        net.setDirty();
        int finalInserted = inserted;
        int finalFailed = failed;
        source.sendSuccess(() -> Component.literal(
                "TACZ 弹药插入完成：成功 " + finalInserted + " 种，失败 " + finalFailed + " 种"
                        + "（每种 " + count + " 个，netId=" + netId + "）"), false);
        return inserted > 0 ? 1 : 0;
    }

    private static int executeInsertAllTaczAttachmentDefault(CommandContext<CommandSourceStack> ctx, long count) {
        CommandSourceStack source = ctx.getSource();
        ServerPlayer executor = source.getPlayer();
        if (executor == null) {
            source.sendFailure(OutputFormatter.createError("error.player_required"));
            return 0;
        }
        DimensionsNet net = DimensionsNet.getPrimaryNetFromPlayer(executor);
        if (net == null) {
            source.sendFailure(OutputFormatter.createError("error.not_in_network"));
            return 0;
        }
        return executeInsertAllTaczAttachmentInternal(source, net, net.getId(), count);
    }

    private static int executeInsertAllTaczAttachment(CommandContext<CommandSourceStack> ctx, int netId, long count) {
        CommandSourceStack source = ctx.getSource();
        if (!PermissionChecker.checkOpPermission(source)) return 0;
        DimensionsNet net = PermissionChecker.checkNetworkExists(source, netId);
        if (net == null) return 0;
        return executeInsertAllTaczAttachmentInternal(source, net, netId, count);
    }

    private static int executeInsertAllTaczAttachmentInternal(CommandSourceStack source, DimensionsNet net,
                                                             int netId, long count) {
        int inserted = 0;
        int failed = 0;
        for (var entry : com.tacz.guns.api.TimelessAPI.getAllCommonAttachmentIndex()) {
            ItemStack stack = buildTaczAttachmentStack(entry.getKey());
            if (stack.isEmpty()) continue;
            KeyAmount remaining = net.getUnifiedStorage().insert(
                    new ItemStackKey(stack.copyWithCount(1)), count, false);
            if (remaining.amount() > 0L) failed++;
            else inserted++;
        }
        net.setDirty();
        int finalInserted = inserted;
        int finalFailed = failed;
        source.sendSuccess(() -> Component.literal(
                "TACZ 配件插入完成：成功 " + finalInserted + " 种，失败 " + finalFailed + " 种"
                        + "（每种 " + count + " 个，netId=" + netId + "）"), false);
        return inserted > 0 ? 1 : 0;
    }
}
