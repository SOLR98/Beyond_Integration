package com.solr98.beyondintegration.feature.process;

import com.solr98.beyondintegration.feature.process.ProcessMachineSettings;
import com.wintercogs.beyonddimensions.api.machine.MachineSettings;

/**
 * 吸入物品「自动处理」的开关位掩码（0.8 线：开关直接落到 BD 机器设置项上）。
 *
 * <p>0.8 线没有旧线的 {@code MagnetSettings}/{@code MagnetMenu}，磁铁走 BD 的机器设置体系
 * （{@code MachineSettings}，值存在物品 NBT 的 {@code machine_settings} 下，UI 由 BD 设置页渲染）。
 * 因此这里不再维护自定义 NBT 字段，而是把每个开关注册成一项布尔 {@code MachineSetting}，
 * 运行时用 {@link #maskOf(MachineSettings)} 折算成位掩码给调度层用。
 */
public final class ProcessFlags {

    /** 附魔拆分（普通附魔物品 + 神化词缀装备 → 单附魔书 + 去附魔/去词缀本体）。 */
    public static final int ENCHANT_SPLIT = 1 << 0;
    /** 神化·分宝石。 */
    public static final int APOTH_GEM = 1 << 2;
    /** 神化·回收词条（拆解词缀装备，按稀有度产出稀有度材料；与分宝石互斥，本体被消耗）。 */
    public static final int APOTH_RECOVER = 1 << 3;
    /** 拆耀魂（仅 1.20.1 Forge + 装拔刀剑时生效）。 */
    public static final int PROUDSOUL = 1 << 5;
    /** 载体级总开关。 */
    public static final int PROCESS_ON = 1 << 15;

    /** 全部策略位。 */
    public static final int STRATEGY_MASK = ENCHANT_SPLIT | APOTH_GEM | APOTH_RECOVER | PROUDSOUL;

    private ProcessFlags() {
    }

    /** 从机器设置折算位掩码；总开关关或服务端模块未启用时返回 0。 */
    public static int maskOf(MachineSettings settings) {
        if (settings == null || settings == MachineSettings.EMPTY) {
            return 0;
        }
        if (!Boolean.TRUE.equals(settings.get(ProcessMachineSettings.ENABLED.get()))) {
            return 0;
        }
        if (!Boolean.TRUE.equals(settings.get(ProcessMachineSettings.PROCESS_ON.get()))) {
            return 0;
        }
        int mask = PROCESS_ON;
        if (Boolean.TRUE.equals(settings.get(ProcessMachineSettings.ENCHANT_SPLIT.get()))) {
            mask |= ENCHANT_SPLIT;
        }
        if (Boolean.TRUE.equals(settings.get(ProcessMachineSettings.APOTH_GEM.get()))) {
            mask |= APOTH_GEM;
        }
        if (Boolean.TRUE.equals(settings.get(ProcessMachineSettings.APOTH_RECOVER.get()))) {
            mask |= APOTH_RECOVER;
        }
        if (Boolean.TRUE.equals(settings.get(ProcessMachineSettings.PROUDSOUL.get()))) {
            mask |= PROUDSOUL;
        }
        return mask;
    }

    public static boolean has(int mask, int flag) {
        return (mask & flag) != 0;
    }

    /** 是否有任何策略被打开（不含总开关位）。 */
    public static boolean hasAnyStrategy(int mask) {
        return (mask & STRATEGY_MASK) != 0;
    }
}
