package com.solr98.beyondintegration.command.tacz;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.solr98.beyondintegration.command.ModuleCommand;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

/**
 * TACZ 模块命令入口：{@code /bdtools tacz ammo ...} 与 {@code /bdtools tacz attachment ...}。
 * <p>旧路径 {@code /bdtools network insert taczAmmo|taczAttachment} 仍保留，二者复用同一套构建器。
 */
public final class TaczCommands implements ModuleCommand {

    @Override
    public String modId() {
        return "tacz";
    }

    @Override
    public LiteralArgumentBuilder<CommandSourceStack> build(CommandBuildContext context) {
        return Commands.literal("tacz")
                .then(TaczInsertCommand.buildAmmo("ammo"))
                .then(TaczInsertCommand.buildAttachment("attachment"));
    }
}
