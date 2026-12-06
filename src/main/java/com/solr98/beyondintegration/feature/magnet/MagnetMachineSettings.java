package com.solr98.beyondintegration.feature.magnet;

import com.mojang.serialization.Codec;
import com.solr98.beyondintegration.BeyondIntegration;
import com.wintercogs.beyonddimensions.api.machine.MachineSetting;
import com.wintercogs.beyonddimensions.api.machine.SettingEditor;
import com.wintercogs.beyonddimensions.api.registry.BDRegistries;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/**
 * 网络磁铁在 BD 设置页上追加的两项可自定义数值设置：
 * <ul>
 *     <li>{@code bi_range}：范围（半径，格；{@code -1} 表示整区块）；</li>
 *     <li>{@code bi_interval}：频率（每次工作间隔 tick）。</li>
 * </ul>
 * 二者替代 BD 原生 {@code RANGE}（6 档），物品/流体共用。由 {@code MachineTypeSettingsMixin}
 * 追加到网络磁铁机器类型的设置列表，复用 BD 的设置页 UI。
 */
public final class MagnetMachineSettings {

    private static final DeferredRegister<MachineSetting<?>> SETTINGS =
            DeferredRegister.create(BDRegistries.MACHINE_SETTING_KEY, BeyondIntegration.MODID);

    private static final String RANGE_LABEL = "ui." + BeyondIntegration.MODID + ".machine.range";
    private static final String RANGE_HINT = "ui." + BeyondIntegration.MODID + ".machine.range.hint";
    private static final String INTERVAL_LABEL = "ui." + BeyondIntegration.MODID + ".machine.interval";
    private static final String INTERVAL_HINT = "ui." + BeyondIntegration.MODID + ".machine.interval.hint";

    /** 范围：半径（格）。1..32，避免扫描体积过大导致卡顿。 */
    public static final RegistryObject<MachineSetting<Integer>> RANGE =
            SETTINGS.register("bi_range", () -> MachineSetting
                    .builder(Codec.INT, 5)
                    .label(RANGE_LABEL)
                    .hint(RANGE_HINT)
                    .editor(SettingEditor.number(1, 32))
                    .build());

    /** 频率：每次工作间隔（tick）。1..1200（1200 与 BD 整区块档一致）。 */
    public static final RegistryObject<MachineSetting<Integer>> INTERVAL =
            SETTINGS.register("bi_interval", () -> MachineSetting
                    .builder(Codec.INT, 10)
                    .label(INTERVAL_LABEL)
                    .hint(INTERVAL_HINT)
                    .editor(SettingEditor.number(1, 1200))
                    .build());

    private MagnetMachineSettings() {}

    public static void register(IEventBus modBus) {
        SETTINGS.register(modBus);
    }
}
