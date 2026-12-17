package com.solr98.beyondintegration.feature.process;

import com.solr98.beyondintegration.feature.enchant.EnchantmentBookSeparatorHandler;
import com.wintercogs.beyonddimensions.api.dimensionnet.DimensionsNet;
import com.wintercogs.beyonddimensions.api.dimensionnet.UnifiedStorage;
import com.wintercogs.beyonddimensions.api.storage.key.KeyAmount;
import com.wintercogs.beyonddimensions.api.storage.key.impl.ItemStackKey;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 批量的网络读写：先模拟、再提交、失败回滚。
 *
 * <p>约束（见设计稿 §5.7）：
 * <ol>
 *   <li>提交前整批预检：每个产物 key 做一次 {@code insert(simulate)}，每种消耗品做一次
 *       {@code extract(simulate)}，任一不足则整批放弃（调用方把原物放行入网）；</li>
 *   <li>提交顺序：先扣消耗品（含 XP 流体）→ 再插产物；</li>
 *   <li>提交中途失败：把已插产物与已扣消耗都尽量还原，返回 false，保证无半成品。</li>
 * </ol>
 */
public final class NetIo {

    private static final Logger LOGGER = LoggerFactory.getLogger("BeyondIntegration/Process");

    private NetIo() {
    }

    /** 整批能否负担（纯模拟，无副作用）。 */
    public static boolean canAfford(DimensionsNet net, BatchPlan plan) {
        if (net == null || plan == null) {
            return false;
        }
        UnifiedStorage storage = net.getUnifiedStorage();
        if (storage == null) {
            return false;
        }
        try {
            for (Map.Entry<ItemStackKey, Long> e : plan.outputs().entrySet()) {
                KeyAmount left = storage.insert(e.getKey(), e.getValue(), true);
                if (!left.isEmpty()) {
                    return false;
                }
            }
            for (Map.Entry<ItemStackKey, Long> e : plan.consumes().entrySet()) {
                KeyAmount got = storage.extract(e.getKey(), e.getValue(), true, false);
                if (got.amount() < e.getValue()) {
                    return false;
                }
            }
            if (plan.xpMb() > 0) {
                KeyAmount got = storage.extract(EnchantmentBookSeparatorHandler.xpFluidKey(),
                        plan.xpMb(), true, false);
                if (got.amount() < plan.xpMb()) {
                    return false;
                }
            }
            return true;
        } catch (Throwable t) {
            LOGGER.warn("吸入处理：整批预检异常，按不可负担处理", t);
            return false;
        }
    }

    /**
     * 提交整批：先扣消耗 → 再插产物。任何一步失败都会尽量回滚并返回 false。
     */
    public static boolean commit(DimensionsNet net, BatchPlan plan) {
        if (!canAfford(net, plan)) {
            return false;
        }
        UnifiedStorage storage = net.getUnifiedStorage();
        Map<ItemStackKey, Long> takenConsumes = new LinkedHashMap<>();
        Map<ItemStackKey, Long> insertedOutputs = new LinkedHashMap<>();
        long takenXp = 0L;
        try {
            // 1) 扣消耗品
            for (Map.Entry<ItemStackKey, Long> e : plan.consumes().entrySet()) {
                KeyAmount got = storage.extract(e.getKey(), e.getValue(), false, false);
                if (got.amount() > 0) {
                    takenConsumes.merge(e.getKey(), got.amount(), Long::sum);
                }
                if (got.amount() < e.getValue()) {
                    return rollback(storage, takenConsumes, takenXp, insertedOutputs);
                }
            }
            // 2) 扣 XP 流体
            if (plan.xpMb() > 0) {
                KeyAmount got = storage.extract(EnchantmentBookSeparatorHandler.xpFluidKey(),
                        plan.xpMb(), false, false);
                takenXp = got.amount();
                if (takenXp < plan.xpMb()) {
                    return rollback(storage, takenConsumes, takenXp, insertedOutputs);
                }
            }
            // 3) 插产物
            for (Map.Entry<ItemStackKey, Long> e : plan.outputs().entrySet()) {
                KeyAmount left = storage.insert(e.getKey(), e.getValue(), false);
                long inserted = e.getValue() - left.amount();
                if (inserted > 0) {
                    insertedOutputs.merge(e.getKey(), inserted, Long::sum);
                }
                if (!left.isEmpty()) {
                    return rollback(storage, takenConsumes, takenXp, insertedOutputs);
                }
            }
            return true;
        } catch (Throwable t) {
            LOGGER.warn("吸入处理：提交异常，回滚本批", t);
            return rollback(storage, takenConsumes, takenXp, insertedOutputs);
        }
    }

    /** 尽量还原：先撤产物，再补回消耗。 */
    private static boolean rollback(UnifiedStorage storage, Map<ItemStackKey, Long> takenConsumes,
                                    long takenXp, Map<ItemStackKey, Long> insertedOutputs) {
        try {
            for (Map.Entry<ItemStackKey, Long> e : insertedOutputs.entrySet()) {
                storage.extract(e.getKey(), e.getValue(), false, false);
            }
            for (Map.Entry<ItemStackKey, Long> e : takenConsumes.entrySet()) {
                storage.insert(e.getKey(), e.getValue(), false);
            }
            if (takenXp > 0) {
                storage.insert(EnchantmentBookSeparatorHandler.xpFluidKey(), takenXp, false);
            }
        } catch (Throwable t) {
            LOGGER.error("吸入处理：回滚失败，可能出现半成品（请检查网络）", t);
        }
        return false;
    }
}
