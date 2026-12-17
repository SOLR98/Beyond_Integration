package com.solr98.beyondintegration.feature.enchant.preset;

import com.solr98.beyondintegration.feature.enchant.EnchantMergeService;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.enchantment.Enchantment;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * 方案套用前的「渲染提示」计算：把方案条目与当前装备的候选对照，得到每一行的状态，
 * 交给界面画成可用/置灰/缺失，而不是直接静默套用。
 */
public final class PresetPreview {

    public enum Status {
        /** 候选存在且当前可操作（有书/可升级/可清除）。 */
        AVAILABLE,
        /** 候选存在但当前不可操作（缺书、冲突、灰显）。 */
        BLOCKED,
        /** 该附魔不在这件装备的候选里（物品不适合 / 已满级且无书）。 */
        NOT_ON_ITEM,
        /** 方案里写的词条 id 在当前环境不存在（缺模组）。 */
        UNKNOWN_ENTRY,
        /** 该种类词条暂未接入（Apotheosis 词缀 / Iron's Spells 属性，待实现）。 */
        NOT_SUPPORTED_YET
    }

    /** 一行预览：条目 + 状态 + 命中的候选（可能为 null）。 */
    public record Line(PresetEntry entry, Status status, @Nullable EnchantMergeService.Candidate candidate) {
    }

    private PresetPreview() {
    }

    public static List<Line> lines(List<EnchantMergeService.Candidate> candidates, MergePreset preset) {
        List<Line> out = new ArrayList<>();
        if (preset == null) {
            return out;
        }
        for (PresetEntry entry : preset.entries()) {
            if (entry.kind() != EntryKind.ENCHANT) {
                out.add(new Line(entry, Status.NOT_SUPPORTED_YET, null));
                continue;
            }
            Enchantment enchant = BuiltInRegistries.ENCHANTMENT.get(entry.id());
            if (enchant == null) {
                out.add(new Line(entry, Status.UNKNOWN_ENTRY, null));
                continue;
            }
            int id = BuiltInRegistries.ENCHANTMENT.getId(enchant);
            EnchantMergeService.Candidate match = null;
            if (candidates != null) {
                for (EnchantMergeService.Candidate c : candidates) {
                    if (c.enchId() == id) {
                        match = c;
                        break;
                    }
                }
            }
            if (match == null) {
                out.add(new Line(entry, Status.NOT_ON_ITEM, null));
            } else {
                out.add(new Line(entry, match.available() ? Status.AVAILABLE : Status.BLOCKED, match));
            }
        }
        return out;
    }

    /** 可实际套用的条目数（对应 {@link Status#AVAILABLE}）。 */
    public static int availableCount(List<Line> lines) {
        int n = 0;
        for (Line line : lines) {
            if (line.status() == Status.AVAILABLE) {
                n++;
            }
        }
        return n;
    }
}
