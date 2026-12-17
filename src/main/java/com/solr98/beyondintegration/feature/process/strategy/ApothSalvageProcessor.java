package com.solr98.beyondintegration.feature.process.strategy;

import com.solr98.beyondintegration.feature.process.AbsorbProcessor;
import com.solr98.beyondintegration.feature.process.BatchPlan;
import com.solr98.beyondintegration.feature.process.ProcessContext;
import com.solr98.beyondintegration.feature.process.ProcessFlags;
import dev.shadowsoffire.apotheosis.adventure.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.adventure.affix.salvaging.SalvagingMenu;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * 神化·回收词条：把有词缀的装备按 Apotheosis 拆解台口径回收成稀有度材料，本体被消耗。
 *
 * <p>直接复用数据包的拆解配方：{@code SalvagingMenu.salvageItem(level, stack)} 会按配方的
 * {@code min..max} 随机滚出产物，与游戏里拆解台完全一致。
 */
public final class ApothSalvageProcessor implements AbsorbProcessor {

    @Override
    public int flag() {
        return ProcessFlags.APOTH_RECOVER;
    }

    @Override
    public int priority() {
        return 20;
    }

    @Override
    public boolean applies(ItemStack in, ProcessContext ctx) {
        try {
            return AffixHelper.hasAffixes(in);
        } catch (Throwable t) {
            return false;
        }
    }

    @Nullable
    @Override
    public BatchPlan plan(ItemStack in, ProcessContext ctx) {
        List<ItemStack> results;
        try {
            results = SalvagingMenu.salvageItem(ctx.level(), in.copyWithCount(1));
        } catch (Throwable t) {
            return null;
        }
        if (results == null || results.isEmpty()) {
            return null;
        }
        long count = in.getCount();
        BatchPlan plan = new BatchPlan();
        for (ItemStack result : results) {
            if (result == null || result.isEmpty()) {
                continue;
            }
            plan.addOutput(result, result.getCount() * count);
        }
        if (plan.isEmpty()) {
            return null;
        }
        plan.markConsumed(in);
        return plan;
    }
}
