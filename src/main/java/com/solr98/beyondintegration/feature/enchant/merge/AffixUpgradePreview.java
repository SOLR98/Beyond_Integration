package com.solr98.beyondintegration.feature.enchant.merge;

import com.solr98.beyondintegration.CommandConfig;
import dev.shadowsoffire.apotheosis.adventure.affix.AffixInstance;
import dev.shadowsoffire.apotheosis.adventure.affix.AffixType;
import dev.shadowsoffire.apotheosis.adventure.loot.LootRarity;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * 稀有度升级的「给玩家看」的结果模型：不兼容词缀清单 + 可新增候选 + 费用，
 * 以及对应的提示文案（面板渲染与提交失败/成功时都用这一份）。
 */
public final class AffixUpgradePreview {

    /** 一条不兼容词缀（id + 显示名 + 类型 + 当前强度）。类型用于在 UI 里筛出同类替换候选。 */
    public record Broken(ResourceLocation id, Component name, AffixType type, float level) {
    }

    private final String targetRarityName;
    private final List<Broken> broken;
    private final List<AffixUpgradePlanner.Option> candidates;
    private final int materialCost;
    private final boolean requireSigil;

    private AffixUpgradePreview(String targetRarityName, List<Broken> broken,
                                List<AffixUpgradePlanner.Option> candidates,
                                int materialCost, boolean requireSigil) {
        this.targetRarityName = targetRarityName;
        this.broken = broken;
        this.candidates = candidates;
        this.materialCost = materialCost;
        this.requireSigil = requireSigil;
    }

    /** 计算预览（只读）。 */
    public static AffixUpgradePreview of(ItemStack stack, LootRarity targetRarity) {
        String rarityName = targetRarity == null ? "?"
                : dev.shadowsoffire.apotheosis.adventure.loot.RarityRegistry.INSTANCE.getKey(targetRarity).toString();
        List<Broken> broken = new ArrayList<>();
        if (stack != null && targetRarity != null) {
            for (AffixInstance inst : AffixUpgradePlanner.incompatible(stack, targetRarity)) {
                ResourceLocation id = inst.affix().getId();
                Component name;
                try {
                    name = inst.getName(true);
                } catch (Throwable t) {
                    name = Component.literal(id.toString());
                }
                AffixType type = inst.affix().get().getType();
                broken.add(new Broken(id, name, type, inst.level()));
            }
        }
        List<AffixUpgradePlanner.Option> candidates =
                stack == null || targetRarity == null ? List.of() : AffixUpgradePlanner.candidates(stack, targetRarity);
        int materialCost = CommandConfig.absorbMergeRarityUpgradeMaterials();
        boolean sigil = CommandConfig.absorbMergeRequireSigil();
        return new AffixUpgradePreview(rarityName, broken, candidates, materialCost, sigil);
    }

    public String targetRarityName() {
        return targetRarityName;
    }

    public List<Broken> broken() {
        return broken;
    }

    public List<AffixUpgradePlanner.Option> candidates() {
        return candidates;
    }

    public int materialCost() {
        return materialCost;
    }

    public boolean requireSigil() {
        return requireSigil;
    }

    public boolean hasBroken() {
        return !broken.isEmpty();
    }

    /**
     * 面板/聊天用的提示行：先给「会失效的词缀」标题，再逐条列出，
     * 最后按配置说明新增策略（DISABLED / RANDOM / SELECT）。
     */
    public List<Component> messages() {
        List<Component> out = new ArrayList<>();
        if (hasBroken()) {
            out.add(Component.translatable("gui.beyond_integration.merge.incompatible.header",
                    targetRarityName, broken.size()).withStyle(ChatFormatting.RED));
            for (Broken b : broken) {
                out.add(Component.literal(" • ").append(b.name()).withStyle(ChatFormatting.GRAY));
            }
            AffixAddMode mode = CommandConfig.absorbMergeAffixAddMode();
            String key = switch (mode) {
                case DISABLED -> "gui.beyond_integration.merge.incompatible.mode.disabled";
                case RANDOM -> "gui.beyond_integration.merge.incompatible.mode.random";
                case SELECT -> "gui.beyond_integration.merge.incompatible.mode.select";
            };
            out.add(Component.translatable(key).withStyle(ChatFormatting.YELLOW));
        }
        if (materialCost > 0) {
            out.add(Component.translatable("gui.beyond_integration.merge.cost.materials", materialCost)
                    .withStyle(ChatFormatting.GRAY));
        }
        if (requireSigil) {
            out.add(Component.translatable("gui.beyond_integration.merge.cost.sigil").withStyle(ChatFormatting.GRAY));
        }
        return out;
    }

    /** 提交被拒绝（存在不兼容词缀且未做替换选择）时的提示。 */
    public static Component blockedMessage(int brokenCount) {
        return Component.translatable("gui.beyond_integration.merge.incompatible.blocked", brokenCount)
                .withStyle(ChatFormatting.RED);
    }

    /** 成功提示：目标稀有度、替换数、新增数。 */
    public static Component successMessage(String rarityName, int replaced, int added) {
        return Component.translatable("gui.beyond_integration.merge.upgraded", rarityName, replaced, added)
                .withStyle(ChatFormatting.GREEN);
    }
}
