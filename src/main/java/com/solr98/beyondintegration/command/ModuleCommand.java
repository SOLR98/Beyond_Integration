package com.solr98.beyondintegration.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;

/**
 * 联动模块命令契约。
 * <p>模块命令只负责构建自己的分支，不自行注册；由 {@code command.BDNetworkCommands}
 * 在 {@code RegisterCommandsEvent} 中遍历、按 {@link #modId()} 门控后挂到 {@code /bdtools} 下。
 * <p>实现类必须保证：类本身不 import 第三方模组类型（避免未装模组时类加载失败），
 * 需要第三方行为时交给模块内的服务类，并按需在模块内做门控。
 */
public interface ModuleCommand {

    /** 目标模组 ID（如 {@code tacz}、{@code apotheosis}），用于注册期门控。 */
    String modId();

    /** 构建命令分支；返回 null 表示本次不挂载。 */
    LiteralArgumentBuilder<CommandSourceStack> build(CommandBuildContext context);
}
