package com.solr98.beyondintegration.feature.enchant.preset;

/**
 * 合并方案里「词条」的种类。
 *
 * <ul>
 *   <li>{@code ENCHANT}：原版附魔（有等级，靠同名同级的书升级）；</li>
 *   <li>{@code AFFIX}：Apotheosis 词缀（有等级/稀有度，可升级）；</li>
 *   <li>{@code ATTRIBUTE}：Iron's Spells 属性词条（数值型，可升级）。</li>
 * </ul>
 */
public enum EntryKind {
    ENCHANT,
    AFFIX,
    ATTRIBUTE;

    /** 解析：未知/缺省 → {@link #ENCHANT}（兼容旧方案文件）。 */
    public static EntryKind parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return ENCHANT;
        }
        return switch (raw.trim().toLowerCase(java.util.Locale.ROOT)) {
            case "affix" -> AFFIX;
            case "attribute" -> ATTRIBUTE;
            default -> ENCHANT;
        };
    }
}
