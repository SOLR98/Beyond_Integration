package com.solr98.beyondintegration.feature.process;

import com.mojang.serialization.Codec;
import com.solr98.beyondintegration.BeyondIntegration;
import com.wintercogs.beyonddimensions.api.machine.MachineSetting;
import com.wintercogs.beyonddimensions.api.machine.SettingEditor;
import com.wintercogs.beyonddimensions.api.registry.BDRegistries;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/**
 * 吸入处理模块的开关项（注册到 BD 机器设置体系，UI 由 BD 设置页自动渲染）。
 *
 * <p>0.8 线磁铁/漏斗统一走 BD {@code MachineSettings}（值存物品 NBT 的 {@code machine_settings}），
 * 所以这里不再自建 NBT 字段与菜单：每项开关就是一个布尔 {@code MachineSetting}，
 * 由 {@code MachineTypeSettingsMixin} 追加到网络磁铁的机器类型上。
 *
 * <p>两级总开关：{@link #ENABLED}（服务端/全局，默认关）+ {@link #PROCESS_ON}（每台载体，默认关），
 * 两者都开且对应策略位开时才会处理（见 {@link ProcessFlags#maskOf}）。
 */
public final class ProcessMachineSettings {

    private static final DeferredRegister<MachineSetting<?>> SETTINGS =
            DeferredRegister.create(BDRegistries.MACHINE_SETTING_KEY, BeyondIntegration.MODID);

    private static final String PREFIX = "ui." + BeyondIntegration.MODID + ".process.";

    /** 模块总开关（默认关，保证旧存档行为不变）。 */
    public static final RegistryObject<MachineSetting<Boolean>> ENABLED =
            bool("bi_process_enabled", "enabled");

    /** 载体级总开关。 */
    public static final RegistryObject<MachineSetting<Boolean>> PROCESS_ON =
            bool("bi_process_on", "on");

    /** 附魔拆分（含神化分附魔）。 */
    public static final RegistryObject<MachineSetting<Boolean>> ENCHANT_SPLIT =
            bool("bi_process_enchant_split", "enchant_split");

    /** 神化·分宝石。 */
    public static final RegistryObject<MachineSetting<Boolean>> APOTH_GEM =
            bool("bi_process_apoth_gem", "apoth_gem");

    /** 神化·回收词条（拆解词缀装备为稀有度材料，本体消耗）。 */
    public static final RegistryObject<MachineSetting<Boolean>> APOTH_RECOVER =
            bool("bi_process_apoth_recover", "apoth_recover");

    /** 拆耀魂（仅装了拔刀剑时显示）。 */
    public static final RegistryObject<MachineSetting<Boolean>> PROUDSOUL =
            bool("bi_process_proudsoul", "proudsoul");

    private ProcessMachineSettings() {
    }

    private static RegistryObject<MachineSetting<Boolean>> bool(String id, String labelSuffix) {
        String label = PREFIX + labelSuffix;
        String hint = label + ".hint";
        return SETTINGS.register(id, () -> MachineSetting
                .builder(Codec.BOOL, false)
                .label(label)
                .hint(hint)
                .editor(SettingEditor.toggle(Boolean.TRUE, Boolean.FALSE))
                .build());
    }

    public static void register(IEventBus modBus) {
        SETTINGS.register(modBus);
    }
}
