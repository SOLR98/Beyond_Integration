package com.solr98.beyondintegration.command.apoth;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.solr98.beyondintegration.command.ModuleCommand;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

/**
 * 神化（Apotheosis）模块命令入口：{@code /bdtools apoth potionCharm ...}。
 * <p>旧路径 {@code /bdtools network insert potionCharm} 仍保留，二者复用同一套构建器。
 */
public final class ApothCommands implements ModuleCommand {

    @Override
    public String modId() {
        return "apotheosis";
    }

    @Override
    public LiteralArgumentBuilder<CommandSourceStack> build(CommandBuildContext context) {
        return Commands.literal("apoth")
                .then(ApothInsertCommand.build(context));
    }
}
