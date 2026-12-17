package com.solr98.beyondintegration.feature.enchant.merge;

import com.solr98.beyondintegration.CommandConfig;
import com.wintercogs.beyonddimensions.api.dimensionnet.DimensionsNet;
import com.wintercogs.beyonddimensions.api.dimensionnet.UnifiedStorage;
import com.wintercogs.beyonddimensions.api.storage.key.KeyAmount;
import com.wintercogs.beyonddimensions.api.storage.key.impl.ItemStackKey;
import dev.shadowsoffire.apotheosis.adventure.Adventure;
import dev.shadowsoffire.apotheosis.adventure.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.adventure.affix.AffixInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * 神化词缀「等级升级」：每次 +0.25（与强化台一致），消耗强化符（数量可配置）。
 *
 * <p>与 {@code AugmentingMenu} 同路径：{@code applyAffix(inst.withNewLevel(level + 0.25f))}。
 */
public final class AffixLevelUpService {

    public record Outcome(boolean ok, Component message, float level) {
    }

    private AffixLevelUpService() {
    }

    public static Outcome upgrade(DimensionsNet net, ItemStack stack, ResourceLocation affixId) {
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
        if (target.level() >= 1.0F) {
            return fail("gui.beyond_integration.merge.fail.affix_max");
        }
        int cost = Math.max(0, CommandConfig.absorbMergeAffixLevelCostSigils());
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
        float next = Math.min(1.0F, target.level() + 0.25F);
        AffixHelper.applyAffix(stack, target.withNewLevel(next));
        return new Outcome(true,
                Component.translatable("gui.beyond_integration.merge.affix_upgraded",
                        affixId.toString(), Math.round(next * 100)),
                next);
    }

    private static Outcome fail(String key) {
        return new Outcome(false, Component.translatable(key), 0F);
    }
}
