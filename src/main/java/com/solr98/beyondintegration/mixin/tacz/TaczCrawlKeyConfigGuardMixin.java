package com.solr98.beyondintegration.mixin.tacz;

import com.tacz.guns.client.input.CrawlKey;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * TACZ 兼容兜底：{@code CrawlKey.onCrawlHoldingInput}（ClientTickEvent.Post）会在客户端 tick
 * 读取 {@code KeyConfig.HOLD_TO_CRAWL}，而在某些加载时序下 client config 尚未加载，
 * 触发 {@code IllegalStateException: Cannot get config value before config is loaded} 崩溃。
 * <p>此处在方法 HEAD 预检配置：未加载时取消本次 tick（crawl 暂不生效，配置加载后自然恢复）。
 * <p>仅 TACZ 加载时应用（MixinPlugin 的 tacz 门控）。
 */
@Pseudo
@Mixin(value = CrawlKey.class, remap = false)
public class TaczCrawlKeyConfigGuardMixin {

    @Inject(method = "onCrawlHoldingInput", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void beyond$skipWhenConfigNotLoaded(ClientTickEvent.Post event, CallbackInfo ci) {
        try {
            com.tacz.guns.config.client.KeyConfig.HOLD_TO_CRAWL.get();
        } catch (IllegalStateException notLoaded) {
            ci.cancel();
        }
    }
}
