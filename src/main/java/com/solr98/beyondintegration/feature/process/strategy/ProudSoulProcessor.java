package com.solr98.beyondintegration.feature.process.strategy;

import com.solr98.beyondintegration.CommandConfig;
import com.solr98.beyondintegration.feature.process.AbsorbProcessor;
import com.solr98.beyondintegration.feature.process.BatchPlan;
import com.solr98.beyondintegration.feature.process.ProcessContext;
import com.solr98.beyondintegration.feature.process.ProcessFlags;
import mods.flammpfeil.slashblade.capability.slashblade.ISlashBladeState;
import mods.flammpfeil.slashblade.item.ItemSlashBlade;
import mods.flammpfeil.slashblade.registry.SlashBladeItems;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * 拆耀魂策略（仅 1.20.1 Forge，且需要装拔刀剑）。
 *
 * <p>按「先解析原版数值」的口径：直接读 {@code ISlashBladeState#getProudSoulCount()}（拔刀剑本体上的
 * {@code proudSoul} NBT），按配置兑率 {@code absorb_process.proudsoul_ratio}（每 N 点 → 1 个耀魂物品）
 * 产出 {@code slashblade:proudsoul}，本体保留（耀魂清零或保留余数），其余 NBT（精炼/击杀/附魔/SE）原样。
 */
public final class ProudSoulProcessor implements AbsorbProcessor {

    /** 拔刀剑本源 NBT 键（见 ISlashBladeState#serializeNBT）。 */
    private static final String PROUD_SOUL_TAG = "proudSoul";

    @Override
    public int flag() {
        return ProcessFlags.PROUDSOUL;
    }

    @Override
    public int priority() {
        return 40;
    }

    @Override
    public boolean applies(ItemStack in, ProcessContext ctx) {
        return readProudSoul(in) > 0;
    }

    @Nullable
    @Override
    public BatchPlan plan(ItemStack in, ProcessContext ctx) {
        int proudSoul = readProudSoul(in);
        if (proudSoul <= 0) {
            return null;
        }
        int ratio = Math.max(1, CommandConfig.absorbProcessProudsoulRatio());
        int count = proudSoul / ratio;
        if (count <= 0) {
            return null;
        }
        int remainder = proudSoul % ratio;
        BatchPlan plan = new BatchPlan();
        plan.addOutput(new ItemStack(SlashBladeItems.PROUDSOUL.get(), count), count);

        // 本体：复制后把耀魂清零（或保留余数），其余状态不动
        ItemStack body = in.copy();
        writeProudSoul(body, CommandConfig.absorbProcessProudsoulKeepRemainder() ? remainder : 0);
        plan.addOutput(body, 1);
        plan.markConsumed(in);
        return plan;
    }

    /** 读本体耀魂数：优先走 capability（与模组自身行为一致），失败退回 NBT。 */
    private static int readProudSoul(ItemStack stack) {
        try {
            ISlashBladeState state = stack.getCapability(ItemSlashBlade.BLADESTATE).orElse(null);
            if (state != null) {
                return Math.max(0, state.getProudSoulCount());
            }
        } catch (Throwable ignored) {
            // 未装拔刀剑 / capability 异常 → 退回 NBT
        }
        try {
            return stack.hasTag() ? Math.max(0, stack.getTag().getInt(PROUD_SOUL_TAG)) : 0;
        } catch (Throwable t) {
            return 0;
        }
    }

    /** 写本体耀魂数：capability 与 NBT 双写，保证复制体入网后读到新值。 */
    private static void writeProudSoul(ItemStack stack, int value) {
        try {
            ISlashBladeState state = stack.getCapability(ItemSlashBlade.BLADESTATE).orElse(null);
            if (state != null) {
                state.setProudSoulCount(value);
            }
        } catch (Throwable ignored) {
            // 同上
        }
        stack.getOrCreateTag().putInt(PROUD_SOUL_TAG, value);
    }
}
