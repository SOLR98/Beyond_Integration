package com.solr98.beyondintegration.client;

import com.solr98.beyondintegration.feature.enchant.EnchantMergeService;

import java.util.List;

/**
 * 「附魔合并」页的客户端缓存（由 {@code EnchantMergeStatePacket} 更新）。
 * <p>服务端扫描出的候选与网络 XP 余额；页面 snapshot 读这里，提交后服务端会再推一份。
 */
public final class EnchantMergeClientState {

    private static volatile List<EnchantMergeService.Candidate> candidates = List.of();
    private static volatile long xp = 0L;
    /** 服务端下发的稀有度掷骰种子；{@code token == -1} 表示还没有。 */
    private static volatile long rollSeed = 0L;
    private static volatile int rollSeedOrdinal = -1;

    private EnchantMergeClientState() {
    }

    /** 服务端下发种子（S2C {@code RarityRollPacket}）。 */
    public static void setRollSeed(long seed, int rarityOrdinal) {
        rollSeed = seed;
        rollSeedOrdinal = rarityOrdinal;
    }

    /** 当前可用的种子；与目标档位不匹配时返回 {@code null}。 */
    public static Long rollSeed(int rarityOrdinal) {
        return rollSeedOrdinal == rarityOrdinal ? rollSeed : null;
    }

    public static void clearRollSeed() {
        rollSeedOrdinal = -1;
    }

    public static void set(List<EnchantMergeService.Candidate> list, long networkXp) {
        candidates = List.copyOf(list == null ? List.of() : list);
        xp = networkXp;
    }

    public static List<EnchantMergeService.Candidate> candidates() {
        return candidates;
    }

    public static long xp() {
        return xp;
    }

    public static void reset() {
        candidates = List.of();
        xp = 0L;
        rollSeedOrdinal = -1;
    }
}
