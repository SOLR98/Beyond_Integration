package com.solr98.beyondintegration.feature.enchant.preset;

import net.minecraft.resources.ResourceLocation;

/**
 * 合并方案中的一条词条：种类 + 注册名（跨存档/加模组稳定）+ 目标等级（0 = 清除）。
 *
 * <p>三类词条统一用「注册名 + 等级」表达：原版附魔 / Apotheosis 词缀 / Iron's Spells 属性。
 * 旧方案文件没有 {@code kind} 字段时默认按 {@link EntryKind#ENCHANT} 处理。
 */
public record PresetEntry(EntryKind kind, ResourceLocation id, int level) {

    public PresetEntry {
        kind = kind == null ? EntryKind.ENCHANT : kind;
    }

    /** 兼容旧构造：默认原版附魔。 */
    public PresetEntry(ResourceLocation id, int level) {
        this(EntryKind.ENCHANT, id, level);
    }

    public boolean isRemoval() {
        return level <= 0;
    }
}
