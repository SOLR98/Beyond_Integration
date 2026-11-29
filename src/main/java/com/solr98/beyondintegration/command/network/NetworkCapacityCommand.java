package com.solr98.beyondintegration.command.network;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.solr98.beyondintegration.command.CommandLang;
import com.solr98.beyondintegration.command.util.CommandArgs;
import com.solr98.beyondintegration.command.util.CommandUtils;
import com.solr98.beyondintegration.command.util.OutputFormatter;
import com.solr98.beyondintegration.command.util.PermissionChecker;
import com.wintercogs.beyonddimensions.api.dimensionnet.DimensionsNet;
import com.wintercogs.beyonddimensions.api.dimensionnet.UnifiedStorage;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * 网络容量命令：查看 / 设定 / 增减「单键上限」与「槽位上限」。
 * <p>BD 的两个容量字段命名反直觉，这里统一用命令侧叫法：
 * <ul>
 *   <li><b>单键上限</b>（{@code slotCapacity}）：同一种资源在网络里最多存多少；</li>
 *   <li><b>槽位上限</b>（{@code slotMaxSize}）：网络最多能容纳多少种资源。</li>
 * </ul>
 * <p>修改走 {@link UnifiedStorage#setSlotCapacity(long)} / {@link UnifiedStorage#setSlotMaxSize(int)}，
 * BD 内部会触发 {@code onChange()}（脏标记 + 订阅广播），无需 BI 自己发包。
 * <p>收缩不会删除已有数据：单键上限调低后存量保留但不再接收新量；槽位上限不得低于当前已用槽数。
 */
public final class NetworkCapacityCommand {

    private NetworkCapacityCommand() {
    }

    public static LiteralArgumentBuilder<CommandSourceStack> register() {
        return Commands.literal("capacity")
            // 容量是服主调试项：注册期就限 OP（与 list/generate/batchCreate 一致）
            .requires(source -> CommandUtils.hasOpPermission(source))
            .executes(ctx -> show(ctx, -1))
            .then(Commands.literal("get")
                .executes(ctx -> show(ctx, -1))
                .then(CommandArgs.netId(ctx -> show(ctx, IntegerArgumentType.getInteger(ctx, "netId")))))
            .then(Commands.literal("set")
                .then(Commands.argument("keyLimit", LongArgumentType.longArg(1))
                    .executes(ctx -> set(ctx, LongArgumentType.getLong(ctx, "keyLimit"), -1, -1))
                    .then(Commands.argument("slots", IntegerArgumentType.integer(1))
                        .executes(ctx -> set(ctx, LongArgumentType.getLong(ctx, "keyLimit"),
                                IntegerArgumentType.getInteger(ctx, "slots"), -1))
                        .then(CommandArgs.netId(ctx -> set(ctx, LongArgumentType.getLong(ctx, "keyLimit"),
                                IntegerArgumentType.getInteger(ctx, "slots"),
                                IntegerArgumentType.getInteger(ctx, "netId")))))
                    .then(CommandArgs.netId(ctx -> set(ctx, LongArgumentType.getLong(ctx, "keyLimit"), -1,
                            IntegerArgumentType.getInteger(ctx, "netId"))))))
            .then(Commands.literal("add")
                .then(Commands.argument("delta", LongArgumentType.longArg(1))
                    .executes(ctx -> add(ctx, LongArgumentType.getLong(ctx, "delta"), -1))
                    .then(CommandArgs.netId(ctx -> add(ctx, LongArgumentType.getLong(ctx, "delta"),
                            IntegerArgumentType.getInteger(ctx, "netId"))))))
            .then(Commands.literal("remove")
                .then(Commands.argument("delta", LongArgumentType.longArg(1))
                    .executes(ctx -> remove(ctx, LongArgumentType.getLong(ctx, "delta"), -1))
                    .then(CommandArgs.netId(ctx -> remove(ctx, LongArgumentType.getLong(ctx, "delta"),
                            IntegerArgumentType.getInteger(ctx, "netId"))))))
            .then(Commands.literal("slots")
                .then(Commands.literal("set")
                    .then(Commands.argument("slots", IntegerArgumentType.integer(1))
                        .executes(ctx -> setSlots(ctx, IntegerArgumentType.getInteger(ctx, "slots"), -1))
                        .then(CommandArgs.netId(ctx -> setSlots(ctx, IntegerArgumentType.getInteger(ctx, "slots"),
                                IntegerArgumentType.getInteger(ctx, "netId"))))))
                .then(Commands.literal("add")
                    .then(Commands.argument("delta", IntegerArgumentType.integer(1))
                        .executes(ctx -> addSlots(ctx, IntegerArgumentType.getInteger(ctx, "delta"), -1))
                        .then(CommandArgs.netId(ctx -> addSlots(ctx, IntegerArgumentType.getInteger(ctx, "delta"),
                                IntegerArgumentType.getInteger(ctx, "netId"))))))
                .then(Commands.literal("remove")
                    .then(Commands.argument("delta", IntegerArgumentType.integer(1))
                        .executes(ctx -> removeSlots(ctx, IntegerArgumentType.getInteger(ctx, "delta"), -1))
                        .then(CommandArgs.netId(ctx -> removeSlots(ctx, IntegerArgumentType.getInteger(ctx, "delta"),
                                IntegerArgumentType.getInteger(ctx, "netId")))))));
    }

    /** 解析目标网络：netId&lt;0 用执行者主网络；同时做 OP 权限检查。 */
    private static DimensionsNet resolve(CommandSourceStack source, int netId) {
        if (!PermissionChecker.checkOpPermission(source)) {
            return null;
        }
        if (netId < 0) {
            ServerPlayer player = source.getPlayer();
            if (player == null) {
                source.sendFailure(OutputFormatter.createError("error.player_required"));
                return null;
            }
            DimensionsNet net = DimensionsNet.getPrimaryNetFromPlayer(player);
            if (net == null) {
                source.sendFailure(OutputFormatter.createError("error.not_in_network"));
                return null;
            }
            return net;
        }
        return PermissionChecker.checkNetworkExists(source, netId);
    }

    private static int show(CommandContext<CommandSourceStack> ctx, int netId) {
        CommandSourceStack source = ctx.getSource();
        DimensionsNet net = resolve(source, netId);
        if (net == null) return 0;
        UnifiedStorage storage = net.getUnifiedStorage();
        source.sendSuccess(() -> Component.literal(CommandLang.get(
                "network.capacity.get", net.getId(),
                storage.slotCapacity, storage.slotMaxSize, storage.getSlots())), false);
        return 1;
    }

    private static int set(CommandContext<CommandSourceStack> ctx, long keyLimit, int slots, int netId) {
        CommandSourceStack source = ctx.getSource();
        DimensionsNet net = resolve(source, netId);
        if (net == null) return 0;
        UnifiedStorage storage = net.getUnifiedStorage();

        if (keyLimit < 1L) {
            source.sendFailure(OutputFormatter.createError("network.capacity.error.key_min"));
            return 0;
        }
        if (slots > 0 && !checkSlots(source, storage, slots)) return 0;

        long oldKeyLimit = storage.slotCapacity;
        int oldSlots = storage.slotMaxSize;
        if (slots > 0) storage.setSlotMaxSize(slots);
        storage.setSlotCapacity(keyLimit);

        source.sendSuccess(() -> Component.literal(CommandLang.get(
                "network.capacity.set.success", net.getId(),
                oldKeyLimit + " → " + storage.slotCapacity,
                oldSlots + " → " + storage.slotMaxSize)), false);
        return 1;
    }

    private static int add(CommandContext<CommandSourceStack> ctx, long delta, int netId) {
        CommandSourceStack source = ctx.getSource();
        DimensionsNet net = resolve(source, netId);
        if (net == null) return 0;
        UnifiedStorage storage = net.getUnifiedStorage();

        long old = storage.slotCapacity;
        long next = old > Long.MAX_VALUE - delta ? Long.MAX_VALUE : old + delta;
        storage.setSlotCapacity(next);

        source.sendSuccess(() -> Component.literal(CommandLang.get(
                "network.capacity.key.success", net.getId(), old, next)), false);
        return 1;
    }

    private static int remove(CommandContext<CommandSourceStack> ctx, long delta, int netId) {
        CommandSourceStack source = ctx.getSource();
        DimensionsNet net = resolve(source, netId);
        if (net == null) return 0;
        UnifiedStorage storage = net.getUnifiedStorage();

        long old = storage.slotCapacity;
        long next = old - delta;
        if (next < 1L) {
            source.sendFailure(OutputFormatter.createError("network.capacity.error.key_min"));
            return 0;
        }
        storage.setSlotCapacity(next);

        source.sendSuccess(() -> Component.literal(CommandLang.get(
                "network.capacity.key.success", net.getId(), old, next)), false);
        return 1;
    }

    private static int setSlots(CommandContext<CommandSourceStack> ctx, int slots, int netId) {
        CommandSourceStack source = ctx.getSource();
        DimensionsNet net = resolve(source, netId);
        if (net == null) return 0;
        UnifiedStorage storage = net.getUnifiedStorage();
        if (!checkSlots(source, storage, slots)) return 0;

        int old = storage.slotMaxSize;
        storage.setSlotMaxSize(slots);

        source.sendSuccess(() -> Component.literal(CommandLang.get(
                "network.capacity.slots.success", net.getId(), old, slots)), false);
        return 1;
    }

    private static int addSlots(CommandContext<CommandSourceStack> ctx, int delta, int netId) {
        CommandSourceStack source = ctx.getSource();
        DimensionsNet net = resolve(source, netId);
        if (net == null) return 0;
        UnifiedStorage storage = net.getUnifiedStorage();

        int old = storage.slotMaxSize;
        long next = Math.min((long) Integer.MAX_VALUE, (long) old + delta);
        storage.setSlotMaxSize((int) next);

        source.sendSuccess(() -> Component.literal(CommandLang.get(
                "network.capacity.slots.success", net.getId(), old, next)), false);
        return 1;
    }

    private static int removeSlots(CommandContext<CommandSourceStack> ctx, int delta, int netId) {
        CommandSourceStack source = ctx.getSource();
        DimensionsNet net = resolve(source, netId);
        if (net == null) return 0;
        UnifiedStorage storage = net.getUnifiedStorage();

        int old = storage.slotMaxSize;
        long next = (long) old - delta;
        if (next < 1L) {
            source.sendFailure(OutputFormatter.createError("network.capacity.error.slots_min"));
            return 0;
        }
        if (!checkSlots(source, storage, (int) next)) return 0;
        storage.setSlotMaxSize((int) next);

        source.sendSuccess(() -> Component.literal(CommandLang.get(
                "network.capacity.slots.success", net.getId(), old, next)), false);
        return 1;
    }

    /** 槽位上限不得小于 1，也不得小于当前已用槽数（否则网络无法再新增资源类型）。 */
    private static boolean checkSlots(CommandSourceStack source, UnifiedStorage storage, int slots) {
        if (slots < 1) {
            source.sendFailure(OutputFormatter.createError("network.capacity.error.slots_min"));
            return false;
        }
        int used = storage.getSlots();
        if (slots < used) {
            source.sendFailure(OutputFormatter.createError("network.capacity.error.slots_below_used", used));
            return false;
        }
        return true;
    }
}
