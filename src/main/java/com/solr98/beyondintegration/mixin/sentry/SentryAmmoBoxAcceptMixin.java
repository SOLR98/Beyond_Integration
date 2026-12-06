package com.solr98.beyondintegration.mixin.sentry;

import com.wintercogs.beyonddimensions.common.init.BDDataComponents;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 让哨戒机械臂 1.4 接受 BI 的「维度网络终端」作为弹药箱。
 * <p>1.4 的 {@code addAmmoBox} 先经 {@code canAcceptAmmoBox} 校验，要求物品是 TACZ {@code IAmmoBox}；
 * 而 BI 绑定用的是网络终端（含 {@code BDDataComponents.NET_ID_DATA}），会被拒绝，导致终端进不了弹药箱槽、
 * 哨戒不触发换弹。此处对携带网络 ID 的终端直接放行，使绑定成功（真正的补弹由 BI 的
 * {@code SentryArmReloadMixin} 从网络完成）。
 */
@Pseudo
@Mixin(targets = "euphy.upo.sentrymechanicalarm.content.SentryArmBlockEntity", remap = false)
public class SentryAmmoBoxAcceptMixin {

    @Inject(method = "canAcceptAmmoBox", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void beyond$acceptNetworkTerminal(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (stack != null && !stack.isEmpty()
                && stack.getOrDefault(BDDataComponents.NET_ID_DATA, -1) >= 0) {
            cir.setReturnValue(true);
        }
    }
}
