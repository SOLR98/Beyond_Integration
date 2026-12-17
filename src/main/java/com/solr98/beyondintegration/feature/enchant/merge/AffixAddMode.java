package com.solr98.beyondintegration.feature.enchant.merge;

/**
 * 稀有度升级时「新增词缀」的策略（由配置决定）。
 */
public enum AffixAddMode {
    /** 禁止新增（只替换不兼容的词缀）。 */
    DISABLED,
    /** 允许新增，但新词缀随机抽取。 */
    RANDOM,
    /** 允许新增，由玩家在面板里定向选择（自选）。 */
    SELECT
}
