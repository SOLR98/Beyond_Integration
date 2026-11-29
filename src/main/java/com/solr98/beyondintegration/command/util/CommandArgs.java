package com.solr98.beyondintegration.command.util;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

/**
 * 命令参数构建辅助。
 * <p>集中通用参数（目前只有可选 netId），避免各命令类各自维护一份。
 */
public final class CommandArgs {

    private CommandArgs() {
    }

    /** 可选 netId 参数（0..9999），缺省时由执行器回退到执行者主网络。 */
    public static RequiredArgumentBuilder<CommandSourceStack, Integer> netId(Command<CommandSourceStack> command) {
        return Commands.argument("netId", IntegerArgumentType.integer(0, 9999)).executes(command);
    }
}
