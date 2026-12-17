package com.solr98.beyondintegration.feature.enchant.preset;

import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * 一套可保存的“合并方案”：名字 + 若干目标附魔/等级 + 可选稀有度。
 *
 * <p>稀有度用字符串保存（{@code none}/{@code common}/{@code uncommon}/{@code rare}/{@code epic}/
 * {@code mythic}/{@code ancient}）；物品不支持稀有度时按 {@code none} 处理（由服务端最终裁定）。
 */
public record MergePreset(String name, List<PresetEntry> entries, String rarity) {

    /** 无稀有度时的取值。 */
    public static final String RARITY_NONE = "none";

    public MergePreset {
        entries = entries == null ? List.of() : List.copyOf(entries);
        rarity = rarity == null || rarity.isBlank() ? RARITY_NONE : rarity;
        name = name == null ? "" : name;
    }

    public boolean hasRarity() {
        return !RARITY_NONE.equalsIgnoreCase(rarity);
    }

    public MergePreset withName(String newName) {
        return new MergePreset(newName, entries, rarity);
    }

    /** 解析稀有度（大小写不敏感，接受 `epic` 或 `apotheosis:epic`）；统一为完整 id，无效值返回 {@link #RARITY_NONE}。 */
    public static String normalizeRarity(@Nullable String raw) {
        if (raw == null || raw.isBlank()) {
            return RARITY_NONE;
        }
        String s = raw.trim().toLowerCase(java.util.Locale.ROOT);
        if (s.startsWith("apotheosis:")) {
            s = s.substring("apotheosis:".length());
        }
        return switch (s) {
            case "common", "uncommon", "rare", "epic", "mythic", "ancient" -> "apotheosis:" + s;
            default -> RARITY_NONE;
        };
    }
}
