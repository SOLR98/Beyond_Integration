package com.solr98.beyondintegration.feature.process;

import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * 一种「吸入物品处理」策略：只做判定与规划，不产生副作用。
 *
 * <p>新增策略：实现本接口 → 在 {@link ItemProcessor} 的注册表里按优先级注册 → 加配置开关/位掩码即可，
 * 调度层与接入层无需改动。
 */
public interface AbsorbProcessor {

    /** 对应 {@link ProcessFlags} 中的一个 bit。 */
    int flag();

    /** 越小越先处理（短路：首个产出计划的策略即命中）。 */
    int priority();

    /** 该物品是否可能被本策略处理（轻量判定，避免每条都做重活）。 */
    boolean applies(ItemStack in, ProcessContext ctx);

    /**
     * 生成处理计划（产物 + 消耗），无副作用；不适用或不可处理时返回 {@code null}。
     */
    @Nullable
    BatchPlan plan(ItemStack in, ProcessContext ctx);
}
