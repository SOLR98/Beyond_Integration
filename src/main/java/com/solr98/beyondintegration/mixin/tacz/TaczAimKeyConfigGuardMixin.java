package com.solr98.beyondintegration.mixin.tacz;

import com.tacz.guns.client.input.AimKey;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * TACZ 兼容兜底：{@code AimKey} 的两个 ClientTickEvent 处理方法会在 client config 加载前
 * 读取 {@code KeyConfig.HOLD_TO_AIM}，触发 {@code IllegalStateException: Cannot get config value before config is loaded}。
 * <p>在方法 HEAD 预检配置，未加载时取消本次 tick（配置加载后自然恢复）。
 */
@Pseudo
@Mixin(value = AimKey.class, remap = false)
public class TaczAimKeyConfigGuardMixin {

    @Inject(method = "onAimHoldingPreInput", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void beyond$guardAimHolding(ClientTickEvent.Post event, CallbackInfo ci) {
        try {
            com.tacz.guns.config.client.KeyConfig.HOLD_TO_AIM.get();
        } catch (IllegalStateException notLoaded) {
            ci.cancel();
        }
    }

    @Inject(method = "cancelAim", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void beyond$guardCancelAim(ClientTickEvent.Post event, CallbackInfo ci) {
        try {
            com.tacz.guns.config.client.KeyConfig.HOLD_TO_AIM.get();
        } catch (IllegalStateException notLoaded) {
            ci.cancel();
        }
    }
}
