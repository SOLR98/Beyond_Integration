package com.solr98.beyondintegration.mixin.bounty;

import io.ejekta.bountiful.bounty.BountyData;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * 暴露 Bountiful {@code BountyData} 的私有发奖方法 {@code rewardPlayer}。
 *
 * <p>我们在 {@link BountyDataCashInMixin} 里整段替换了 {@code tryCashIn}，
 * 所以发奖这一步得自己调；Kotlin 的 private 方法只能经 {@link Invoker} 访问。
 */
@Mixin(value = BountyData.class, remap = false)
public interface BountyDataAccessor {

    @Invoker("rewardPlayer")
    void bi$rewardPlayer(Player player);
}
