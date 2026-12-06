package com.solr98.beyondintegration.mixin;

import com.solr98.beyondintegration.CommandConfig;
import com.solr98.beyondintegration.feature.magnet.MagnetHandler;
import com.wintercogs.beyonddimensions.common.item.NetMagnetItem;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 网络磁铁：接管 BD {@code NetMagnetItem.workContent} 与 {@code getTicksPerWork}，
 * 使「范围」按 BI 自定义半径（格）、「频率」按 BI 自定义间隔（tick）生效，物品/流体共用。
 * <p>由 BI 复刻 BD 0.8 的收集逻辑（过滤/例外槽/去向/模糊），故整体接管 {@code workContent}。
 * <p>仅在 {@code magnet.custom_tiers_enabled} 开启时接管。
 */
@Pseudo
@Mixin(value = NetMagnetItem.class, remap = false)
public class NetMagnetItemMixin {

    @Inject(method = "workContent", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void beyond$workContent(ItemStack stack, Level level, Entity holder, int slotId, boolean isSelected, CallbackInfo ci) {
        if (!CommandConfig.magnetCustomTiersEnabled()) {
            return;
        }
        if (!level.isClientSide()) {
            MagnetHandler.handle(stack, level, holder, slotId, isSelected);
        }
        ci.cancel();
    }

    @Inject(method = "getTicksPerWork", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void beyond$ticksPerWork(ItemStack stack, Level level, Entity holder, int slotId, boolean isSelected,
                                     CallbackInfoReturnable<Integer> cir) {
        if (CommandConfig.magnetCustomTiersEnabled()) {
            cir.setReturnValue(MagnetHandler.intervalTicks(stack));
        }
    }
}
