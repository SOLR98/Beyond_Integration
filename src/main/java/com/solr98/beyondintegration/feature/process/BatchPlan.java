package com.solr98.beyondintegration.feature.process;

import com.wintercogs.beyonddimensions.api.storage.key.impl.ItemStackKey;
import net.minecraft.world.item.ItemStack;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * 一个批次（或单条策略对一个物品）的处理计划：产物 + 消耗 + 被命中的原物。
 *
 * <p>只记录「打算做什么」，不产生任何副作用；由 {@link NetIo} 统一模拟/提交/回滚。
 * 产物与消耗品都按 {@link ItemStackKey} 合并（同 key 累加），避免逐物品 N 次存储操作。
 */
public final class BatchPlan {

    /** 产物：key → 数量。 */
    private final Map<ItemStackKey, Long> outputs = new LinkedHashMap<>();
    /** 需要从网络扣的消耗品：key → 数量（不含 XP 流体）。 */
    private final Map<ItemStackKey, Long> consumes = new LinkedHashMap<>();
    /** 被本计划接管的原物（提交成功后要丢弃对应 ItemEntity）。用 identity 集合，避免 ItemStack.equals 干扰。 */
    private final Set<ItemStack> consumedItems = Collections.newSetFromMap(new IdentityHashMap<>());
    /** 需要从网络扣的经验流体（mB，1 XP = 20 mB）。 */
    private long xpMb;

    public void addOutput(ItemStack stack, long count) {
        if (stack == null || stack.isEmpty() || count <= 0) {
            return;
        }
        merge(outputs, new ItemStackKey(stack.copyWithCount(1)), count);
    }

    public void addConsume(ItemStack stack, long count) {
        if (stack == null || stack.isEmpty() || count <= 0) {
            return;
        }
        merge(consumes, new ItemStackKey(stack.copyWithCount(1)), count);
    }

    public void addXp(long mb) {
        if (mb > 0) {
            xpMb += mb;
        }
    }

    /** 标记原物已被本计划接管（提交成功后丢弃该实体）。 */
    public void markConsumed(ItemStack in) {
        if (in != null && !in.isEmpty()) {
            consumedItems.add(in);
        }
    }

    /** 合并另一个计划（同 key 累加）。 */
    public void mergeFrom(BatchPlan other) {
        if (other == null) {
            return;
        }
        other.outputs.forEach((k, v) -> merge(outputs, k, v));
        other.consumes.forEach((k, v) -> merge(consumes, k, v));
        xpMb += other.xpMb;
        consumedItems.addAll(other.consumedItems);
    }

    private static void merge(Map<ItemStackKey, Long> map, ItemStackKey key, long amount) {
        if (amount <= 0) {
            return;
        }
        map.merge(key, amount, Long::sum);
    }

    public Map<ItemStackKey, Long> outputs() {
        return outputs;
    }

    public Map<ItemStackKey, Long> consumes() {
        return consumes;
    }

    public Set<ItemStack> consumedItems() {
        return consumedItems;
    }

    public long xpMb() {
        return xpMb;
    }

    public boolean isEmpty() {
        return outputs.isEmpty() && consumes.isEmpty() && xpMb <= 0;
    }
}
