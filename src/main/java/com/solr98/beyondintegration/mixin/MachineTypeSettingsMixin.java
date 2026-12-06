package com.solr98.beyondintegration.mixin;

import com.solr98.beyondintegration.feature.magnet.MagnetMachineSettings;
import com.wintercogs.beyonddimensions.api.machine.MachineType;
import com.wintercogs.beyonddimensions.common.init.BDItems;
import com.wintercogs.beyonddimensions.common.init.BDMachineSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

/**
 * 在网络磁铁的 BD 设置页里，用 BI 的两项可自定义数值设置替换 BD 原生的 6 档 {@code RANGE}：
 * <ul>
 *     <li>{@code 范围}（半径，格，{-1}=整区块）</li>
 *     <li>{@code 频率}（每次工作间隔 tick）</li>
 * </ul>
 * 在 {@code MachineType.settings()} 返回前，若该类型是网络磁铁，则把 {@code RANGE} 项替换为上述两项。
 * <p>BD 的 {@code MachineType.entries} 构建后不可变，故在 {@code settings()} 返回值上做替换，
 * 使 Compose 设置页按同样的数据驱动方式渲染出数值控件。
 */
@Pseudo
@Mixin(value = MachineType.class, remap = false)
public abstract class MachineTypeSettingsMixin {

    @Inject(method = "settings", at = @At("RETURN"), cancellable = true, remap = false, require = 0)
    private void beyond$replaceRange(CallbackInfoReturnable<List<MachineType.Entry<?>>> cir) {
        MachineType self = (MachineType) (Object) this;
        if (self.icon() != BDItems.NET_MAGNET_ITEM.get()) {
            return;
        }
        List<MachineType.Entry<?>> orig = cir.getReturnValue();
        if (orig == null || orig.isEmpty()) {
            return;
        }
        int rangeIdx = -1;
        for (int i = 0; i < orig.size(); i++) {
            if (orig.get(i).setting() == BDMachineSettings.RANGE.get()) {
                rangeIdx = i;
                break;
            }
        }
        if (rangeIdx < 0) {
            return;
        }
        // 已替换过则跳过（settings() 可能被多次调用）
        for (MachineType.Entry<?> e : orig) {
            if (e.setting() == MagnetMachineSettings.RANGE.get()) {
                return;
            }
        }
        String section = orig.get(rangeIdx).sectionKey();
        MachineType.Builder builder = MachineType.builder(BDItems.NET_MAGNET_ITEM);
        if (section != null) {
            builder.section(section);
        }
        builder.setting(MagnetMachineSettings.RANGE);
        builder.setting(MagnetMachineSettings.INTERVAL);
        List<MachineType.Entry<?>> additions = builder.build().settings();

        List<MachineType.Entry<?>> next = new ArrayList<>();
        boolean inserted = false;
        for (MachineType.Entry<?> e : orig) {
            if (e.setting() == BDMachineSettings.RANGE.get()) {
                if (!inserted) {
                    next.addAll(additions);
                    inserted = true;
                }
                continue;
            }
            next.add(e);
        }
        if (!inserted) {
            next.addAll(additions);
        }
        cir.setReturnValue(next);
    }
}
