package com.solr98.beyondintegration.feature.enchant.merge;

import dev.shadowsoffire.apotheosis.adventure.affix.Affix;
import dev.shadowsoffire.apotheosis.adventure.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.adventure.affix.AffixInstance;
import dev.shadowsoffire.apotheosis.adventure.affix.AffixRegistry;
import dev.shadowsoffire.apotheosis.adventure.affix.AffixType;
import dev.shadowsoffire.apotheosis.adventure.loot.LootCategory;
import dev.shadowsoffire.apotheosis.adventure.loot.LootRarity;
import dev.shadowsoffire.apotheosis.adventure.loot.RarityRegistry;
import dev.shadowsoffire.placebo.reload.DynamicHolder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 稀有度升级的纯规划层（只读，不写物品）：判断哪些词缀在新稀有度下失效、
 * 有哪些合法的新词缀可选、以及新增词缀数量是否超限。
 *
 * <p>真正的写入由调用方在拿到玩家选择后执行（见 BI 的稀有度升级流程）。
 */
public final class AffixUpgradePlanner {

    /** 候选词缀（用于「自选」列表）。 */
    public record Option(ResourceLocation id, AffixType type, String displayId) {
    }

    /** 不参与普通词缀列表的内部词缀。 */
    private static final ResourceLocation DURABLE = new ResourceLocation("apotheosis", "durable");

    private AffixUpgradePlanner() {
    }

    /** 当前装备的词缀里，在新稀有度下会失效（该稀有度没有数值档位/不适用）的那些。 */
    public static List<AffixInstance> incompatible(ItemStack stack, LootRarity target) {
        List<AffixInstance> out = new ArrayList<>();
        if (stack == null || stack.isEmpty() || target == null) {
            return out;
        }
        LootCategory cat = LootCategory.forItem(stack);
        for (AffixInstance inst : AffixHelper.getAffixes(stack).values()) {
            if (!inst.isValid()) {
                continue;
            }
            Affix affix = inst.affix().get();
            if (!affix.canApplyTo(stack, cat, target)) {
                out.add(inst);
            }
        }
        return out;
    }

    /** 在目标稀有度下可以附加到这件装备上的候选词缀（排除已存在的和内部词缀）。 */
    public static List<Option> candidates(ItemStack stack, LootRarity target) {
        List<Option> out = new ArrayList<>();
        if (stack == null || stack.isEmpty() || target == null) {
            return out;
        }
        LootCategory cat = LootCategory.forItem(stack);
        if (cat.isNone()) {
            return out;
        }
        Set<ResourceLocation> existing = new HashSet<>();
        for (AffixInstance inst : AffixHelper.getAffixes(stack).values()) {
            if (inst.isValid()) {
                existing.add(inst.affix().getId());
            }
        }
        for (Affix affix : AffixRegistry.INSTANCE.getValues()) {
            ResourceLocation id = affix.getId();
            if (id.equals(DURABLE) || existing.contains(id)) {
                continue;
            }
            if (affix.getType() == AffixType.DURABILITY) {
                continue;
            }
            if (affix.canApplyTo(stack, cat, target)) {
                out.add(new Option(id, affix.getType(), id.toString()));
            }
        }
        out.sort((a, b) -> a.id().toString().compareTo(b.id().toString()));
        return out;
    }

    /** 当前词缀数（不含耐久词缀）。 */
    public static int affixCount(ItemStack stack) {
        int n = 0;
        for (AffixInstance inst : AffixHelper.getAffixes(stack).values()) {
            if (inst.isValid() && !inst.affix().getId().equals(DURABLE)) {
                n++;
            }
        }
        return n;
    }

    /** 目标稀有度：按序号（0 起）取；越界返回 null。 */
    public static DynamicHolder<LootRarity> byOrdinal(int ordinal) {
        if (ordinal < 0) {
            return null;
        }
        DynamicHolder<LootRarity> holder = RarityRegistry.byOrdinal(ordinal);
        return holder != null && holder.isBound() ? holder : null;
    }

    /** 当前物品稀有度 → 下一档（已是最高档时返回 null）。 */
    public static DynamicHolder<LootRarity> nextRarity(ItemStack stack) {
        DynamicHolder<LootRarity> cur = AffixHelper.getRarity(stack);
        if (cur == null || !cur.isBound()) {
            return null;
        }
        DynamicHolder<LootRarity> next = RarityRegistry.next(cur);
        return next != null && next.isBound() ? next : null;
    }
}
