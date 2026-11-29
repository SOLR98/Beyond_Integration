package com.solr98.beyondintegration.command;

import com.solr98.beyondintegration.api.ModuleCommand;
import com.solr98.beyondintegration.command.apoth.ApothCommands;
import com.solr98.beyondintegration.command.tacz.TaczCommands;

import java.util.List;

/**
 * 模块命令注册表（显式列表，不做注解/反射扫描）。
 * <p>新增联动命令时只需：实现 {@link ModuleCommand}，在这里加一个实例，
 * 剩下的注册与门控由 {@code BDNetworkCommands} 统一处理。
 * <p>显式列表的好处是启动期类加载可控：未装对应模组时，
 * {@code BDNetworkCommands} 在调用 {@link ModuleCommand#build} 前就按 modId 跳过。
 */
public final class ModuleCommands {

    private static final List<ModuleCommand> ALL = List.of(
            new TaczCommands(),
            new ApothCommands()
    );

    private ModuleCommands() {
    }

    public static List<ModuleCommand> all() {
        return ALL;
    }
}
