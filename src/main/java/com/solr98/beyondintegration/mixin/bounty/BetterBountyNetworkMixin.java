package com.solr98.beyondintegration.mixin.bounty;

import com.refinedmods.refinedstorage.api.network.INetwork;
import com.solr98.beyondintegration.feature.bounty.BetterBountyBridge;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.items.IItemHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * 让「更好的悬赏令」（betterbounty）也能从 BD 网络取材。
 *
 * <p>注入它的取材方法 {@code BountyLogic#checkAndConsumeAll(ServerPlayer, INetwork, IItemHandler, List)}
 * 的 HEAD：当它的背包类来源不够、而 BD 主网络能补齐时，由 {@link BetterBountyBridge} 扣除并返回 true；
 * 其余情况一律放行，它自己的「RS 网络 / 方块容器 / 精妙背包」流程完全不受影响。
 *
 * <p>只在 betterbounty 已加载时应用（见 {@code MixinPlugin}），所以不需要把它做成编译期依赖。
 * 目标类是普通 Java 类，方法名不经 MC 混淆，故 {@code remap = false}。
 */
@Mixin(targets = "com.ybm.betterbounty.BountyLogic", remap = false)
public abstract class BetterBountyNetworkMixin {

    @Inject(method = "checkAndConsumeAll", at = @At("HEAD"), cancellable = true, remap = false)
    private static void bi$supplyFromNetwork(ServerPlayer player,
                                             INetwork network,
                                             IItemHandler container,
                                             List<?> requirements,
                                             CallbackInfoReturnable<Boolean> cir) {
        if (BetterBountyBridge.trySupply(player, requirements, container)) {
            cir.cancel();
            cir.setReturnValue(true);
        }
    }
}
