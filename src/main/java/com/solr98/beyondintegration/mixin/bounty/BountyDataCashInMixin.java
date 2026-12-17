package com.solr98.beyondintegration.mixin.bounty;

import com.solr98.beyondintegration.feature.bounty.BountyCashIn;
import io.ejekta.bountiful.bounty.BountyData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 接管 Bountiful 的悬赏提交入口 {@code BountyData#tryCashIn(Player, ItemStack)}。
 *
 * <p>只有在「背包不够、BD 网络能补齐」时 {@link BountyCashIn#tryTakeOver} 才返回 true，
 * 此时取消原方法并返回 true；其余情况直接放行，原生行为完全不变。
 *
 * <p>{@code BountyData} 是 Kotlin 类，方法名不参与 MC 混淆，故 {@code remap = false}。
 */
@Mixin(value = BountyData.class, remap = false)
public abstract class BountyDataCashInMixin {

    private static final Logger LOGGER = LoggerFactory.getLogger("BeyondIntegration/Bounty");

    @Inject(method = "tryCashIn", at = @At("HEAD"), cancellable = true, remap = false)
    private void bi$tryCashIn(Player player, ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        if (player.level().isClientSide) {
            return;
        }
        try {
            if (BountyCashIn.tryTakeOver(serverPlayer, stack, (BountyData) (Object) this)) {
                cir.cancel();
                cir.setReturnValue(true);
            }
        } catch (Throwable t) {
            // 联动出问题也不能拖垮悬赏本身：记录后退回原生提交
            LOGGER.error("BD 网络取材联动异常，退回 Bountiful 原生提交", t);
        }
    }
}
