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
 * 鍦ㄧ綉缁滅閾佺殑 BD 璁剧疆椤甸噷锛岀敤 BI 鐨勪袱椤瑰彲鑷畾涔夋暟鍊艰缃浛鎹?BD 鍘熺敓鐨?6 妗?{@code RANGE}锛?
 * <ul>
 *     <li>{@code 鑼冨洿}锛堝崐寰勶紝鏍硷紝{-1}=鏁村尯鍧楋級</li>
 *     <li>{@code 棰戠巼}锛堟瘡娆″伐浣滈棿闅?tick锛?/li>
 * </ul>
 * 鍦?{@code MachineType.settings()} 杩斿洖鍓嶏紝鑻ヨ绫诲瀷鏄綉缁滅閾侊紝鍒欐妸 {@code RANGE} 椤规浛鎹负涓婅堪涓ら」銆?
 * <p>BD 鐨?{@code MachineType.entries} 鏋勫缓鍚庝笉鍙彉锛屾晠鍦?{@code settings()} 杩斿洖鍊间笂鍋氭浛鎹紝
 * 浣?Compose 璁剧疆椤垫寜鍚屾牱鐨勬暟鎹┍鍔ㄦ柟寮忔覆鏌撳嚭鏁板€兼帶浠躲€?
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
        // 宸叉浛鎹㈣繃鍒欒烦杩囷紙settings() 鍙兘琚娆¤皟鐢級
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
        // 吸入处理开关：0.8 线没有自建菜单，直接挂到 BD 设置页（值存在 machine_settings 里）
        builder.setting(com.solr98.beyondintegration.feature.process.ProcessMachineSettings.ENABLED);
        builder.setting(com.solr98.beyondintegration.feature.process.ProcessMachineSettings.PROCESS_ON);
        builder.setting(com.solr98.beyondintegration.feature.process.ProcessMachineSettings.ENCHANT_SPLIT);
        builder.setting(com.solr98.beyondintegration.feature.process.ProcessMachineSettings.APOTH_GEM);
        builder.setting(com.solr98.beyondintegration.feature.process.ProcessMachineSettings.APOTH_RECOVER);
        if (net.minecraftforge.fml.ModList.get().isLoaded("slashblade")) {
            builder.setting(com.solr98.beyondintegration.feature.process.ProcessMachineSettings.PROUDSOUL);
        }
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
