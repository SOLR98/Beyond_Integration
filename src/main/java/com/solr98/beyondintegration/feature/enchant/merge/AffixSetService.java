package com.solr98.beyondintegration.feature.enchant.merge;

import com.solr98.beyondintegration.CommandConfig;
import com.wintercogs.beyonddimensions.api.dimensionnet.DimensionsNet;
import com.wintercogs.beyonddimensions.api.dimensionnet.UnifiedStorage;
import com.wintercogs.beyonddimensions.api.storage.key.impl.ItemStackKey;
import dev.shadowsoffire.apotheosis.adventure.Adventure;
import dev.shadowsoffire.apotheosis.adventure.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.adventure.affix.AffixInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/**
 * 神化词缀：把某一条词缀设为指定强度（0–100，滑块用）。
 *
 * <p>费用按「每 25% 一个强化符」计，实际数量 = ceil(目标强度 / 25) × 配置单价。
 */
public final class AffixSetService {

    public record Outcome(boolean ok, Component message, int percent) {
    }

    private AffixSetService() {
    }

    public static Outcome setPercent(DimensionsNet net, ItemStack stack, ResourceLocation affixId, int percent) {
        if (net == null || stack == null || stack.isEmpty()) {
            return fail("gui.beyond_integration.merge.fail.no_item");
        }
        AffixInstance target = null;
        for (AffixInstance inst : AffixHelper.getAffixes(stack).values()) {
            if (inst.isValid() && inst.affix().getId().equals(affixId)) {
                target = inst;
                break;
            }
        }
        if (target == null) {
            return fail("gui.beyond_integration.merge.fail.no_affix");
        }
        int clamped = Mth.clamp(percent, 0, 100);
        float level = clamped / 100.0F;
        if (Math.abs(level - target.level()) < 0.001F) {
            return new Outcome(true, Component.translatable("gui.beyond_integration.merge.affix_upgraded",
                    affixId.toString(), clamped), clamped);
        }
        int stepCost = Math.max(0, CommandConfig.absorbMergeAffixLevelCostSigils());
        int steps = Math.max(1, (clamped + 24) / 25);
        int cost = stepCost * steps;
        UnifiedStorage storage = net.getUnifiedStorage();
        if (cost > 0) {
            ItemStackKey sigil = new ItemStackKey(new ItemStack(Adventure.Items.SIGIL_OF_ENHANCEMENT.get()));
            if (storage.extract(sigil, cost, true, false).amount() < cost) {
                return fail("gui.beyond_integration.merge.fail.materials");
            }
            if (storage.extract(sigil, cost, false, false).amount() < cost) {
                return fail("gui.beyond_integration.merge.fail.materials");
            }
        }
        AffixHelper.applyAffix(stack, target.withNewLevel(level));
        return new Outcome(true, Component.translatable("gui.beyond_integration.merge.affix_upgraded",
                affixId.toString(), clamped), clamped);
    }

    private static Outcome fail(String key) {
        return new Outcome(false, Component.translatable(key), 0);
    }
}
