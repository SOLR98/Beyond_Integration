package com.solr98.beyondintegration.feature.process.strategy;

import com.solr98.beyondintegration.feature.process.AbsorbProcessor;
import com.solr98.beyondintegration.feature.process.BatchPlan;
import com.solr98.beyondintegration.feature.process.ProcessContext;
import com.solr98.beyondintegration.feature.process.ProcessFlags;
import dev.shadowsoffire.apotheosis.adventure.Adventure;
import dev.shadowsoffire.apotheosis.adventure.socket.SocketHelper;
import dev.shadowsoffire.apotheosis.adventure.socket.SocketedGems;
import dev.shadowsoffire.apotheosis.adventure.socket.gem.GemInstance;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * 神化·分宝石：用「摘除符石」把装备里的宝石取出来（本体保留，socket 清空）。
 *
 * <p>与 Apotheosis 的官方 {@code WithdrawalRecipe} 同口径：每件装备消耗 1 个
 * {@code apotheosis:sigil_of_withdrawal}，产出本体 + 全部有效宝石。
 */
public final class ApothGemProcessor implements AbsorbProcessor {

    @Override
    public int flag() {
        return ProcessFlags.APOTH_GEM;
    }

    @Override
    public int priority() {
        return 10;
    }

    @Override
    public boolean applies(ItemStack in, ProcessContext ctx) {
        try {
            return hasGem(in);
        } catch (Throwable t) {
            return false;
        }
    }

    @Nullable
    @Override
    public BatchPlan plan(ItemStack in, ProcessContext ctx) {
        SocketedGems gems;
        try {
            gems = SocketHelper.getGems(in);
        } catch (Throwable t) {
            return null;
        }
        if (gems == null || gems.isEmpty()) {
            return null;
        }
        long count = in.getCount();
        BatchPlan plan = new BatchPlan();

        // 1) 宝石逐个取出（只取有效的）
        boolean anyGem = false;
        for (int i = 0; i < gems.size(); i++) {
            GemInstance gem = gems.get(i);
            if (gem == null || !gem.isValid()) {
                continue;
            }
            ItemStack gemStack = gem.gemStack();
            if (gemStack == null || gemStack.isEmpty()) {
                continue;
            }
            plan.addOutput(gemStack.copy(), count);
            anyGem = true;
        }
        if (!anyGem) {
            return null;
        }

        // 2) 本体：清空 socket 后保留
        ItemStack body = in.copy();
        SocketHelper.setGems(body, SocketedGems.EMPTY);
        plan.addOutput(body, count);

        // 3) 消耗摘除符石（每件 1 个）
        plan.addConsume(new ItemStack(Adventure.Items.SIGIL_OF_WITHDRAWAL.get()), count);
        plan.markConsumed(in);
        return plan;
    }

    private static boolean hasGem(ItemStack in) {
        SocketedGems gems = SocketHelper.getGems(in);
        if (gems == null) {
            return false;
        }
        for (int i = 0; i < gems.size(); i++) {
            GemInstance gem = gems.get(i);
            if (gem != null && gem.isValid()) {
                return true;
            }
        }
        return false;
    }
}
