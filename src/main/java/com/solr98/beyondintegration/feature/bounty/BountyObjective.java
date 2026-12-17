package com.solr98.beyondintegration.feature.bounty;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Optional;

/**
 * 一条悬赏需求（Bountiful 的 objective），从悬赏物品的 NBT JSON 解析得到。
 *
 * <p>只区分三类：{@code ITEM}（精确物品）、{@code ITEM_TAG}（物品标签）、{@code CRITERIA}
 * （计分条件，不需要交物品）。类型按 Bountiful 的 {@code logicId} 后缀判定，
 * 与 Bountiful 自身的 {@code IBountyObjective} 实现保持一致。
 */
public record BountyObjective(String id, Kind kind, String content, int amount, int current) {

    /** 需求类型。 */
    public enum Kind {
        ITEM,
        ITEM_TAG,
        CRITERIA
    }

    /**
     * 按 Bountiful 的 {@code logicId}（如 {@code bountiful:item_tag}）判定类型。
     *
     * <p>只认「要交物品」的两种：{@code item} / {@code item_tag}。其余（{@code criteria}、
     * {@code entity}、{@code command} 以及未知/缺失值）一律按 {@link Kind#CRITERIA} 处理——
     * 它们只看进度、不消耗物品，避免把实体/命令目标误当成物品目标去扣材料。
     */
    public static Kind kindOf(String logicId) {
        if (logicId == null || logicId.isBlank()) {
            return Kind.CRITERIA;
        }
        String simple = logicId.contains(":")
                ? logicId.substring(logicId.lastIndexOf(':') + 1)
                : logicId;
        return switch (simple) {
            case "item_tag" -> Kind.ITEM_TAG;
            case "item" -> Kind.ITEM;
            default -> Kind.CRITERIA;
        };
    }

    /** 是否需要用物品来满足（CRITERIA 不需要）。 */
    public boolean consumesItems() {
        return kind != Kind.CRITERIA;
    }

    /** CRITERIA 类目标的完成判定：只比进度，不交物品。 */
    public boolean isCriteriaComplete() {
        return current >= amount;
    }

    /** 该物品是否满足本条需求。 */
    public boolean matches(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        ResourceLocation id = ResourceLocation.tryParse(content);
        if (id == null) {
            return false;
        }
        return switch (kind) {
            case ITEM_TAG -> stack.is(TagKey.create(Registries.ITEM, id));
            case ITEM -> {
                Item item = ForgeRegistries.ITEMS.getValue(id);
                yield item != null && stack.getItem() == item;
            }
            default -> false;
        };
    }

    /** 生成「缺失清单」用的展示栈；取不到时用屏障占位。 */
    public ItemStack displayStack(int count) {
        int size = Math.max(1, count);
        ResourceLocation id = ResourceLocation.tryParse(content);
        if (id != null) {
            if (kind == Kind.ITEM_TAG) {
                Optional<HolderSet.Named<Item>> tag =
                        BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM, id));
                Optional<Item> first = tag.flatMap(set -> set.stream().findFirst()).map(Holder::value);
                if (first.isPresent()) {
                    return new ItemStack(first.get(), size);
                }
            } else if (kind == Kind.ITEM) {
                Item item = ForgeRegistries.ITEMS.getValue(id);
                if (item != null) {
                    return new ItemStack(item, size);
                }
            }
        }
        return new ItemStack(Items.BARRIER, size);
    }
}
