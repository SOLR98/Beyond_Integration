package com.solr98.beyondintegration.feature.process;

import com.solr98.beyondintegration.feature.process.strategy.ApothGemProcessor;
import com.solr98.beyondintegration.feature.process.strategy.ApothSalvageProcessor;
import com.solr98.beyondintegration.feature.process.strategy.ProudSoulProcessor;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;

/**
 * 吸入物品处理的调度层：按优先级逐项匹配策略生成计划，聚合成整批后交给 {@link NetIo}。
 *
 * <p>语义（设计稿 §5.3 / §5.7）：
 * <ul>
 *   <li>默认整批「全有或全无」：预检失败 → 整批原物放行；</li>
 *   <li>未命中/未处理的物品由调用方按原逻辑入网；</li>
 *   <li>策略异常视为未命中（不拖垮整批）。</li>
 * </ul>
 */
public final class ItemProcessor {

    private static final Logger LOGGER = LoggerFactory.getLogger("BeyondIntegration/Process");

    /** 策略注册表：按 priority 升序。新增策略在这里注册即可。 */
    // 目前尚无已实装策略（自动熔炼已按要求移除）；接入新策略时在此 new 出来即可。
    private static final List<AbsorbProcessor> STRATEGIES = new ArrayList<>(List.of(
            new ApothGemProcessor(),
            new ApothSalvageProcessor(),
            new ProudSoulProcessor()
    ));

    static {
        STRATEGIES.sort(Comparator.comparingInt(AbsorbProcessor::priority));
    }

    private ItemProcessor() {
    }

    /** 单条物品：返回命中的策略计划；无策略命中返回 null。 */
    @Nullable
    public static BatchPlan planOne(ItemStack in, ProcessContext ctx, int mask) {
        for (AbsorbProcessor strategy : STRATEGIES) {
            if (!ProcessFlags.has(mask, strategy.flag())) {
                continue;
            }
            try {
                if (!strategy.applies(in, ctx)) {
                    continue;
                }
                BatchPlan plan = strategy.plan(in, ctx);
                if (plan != null && !plan.isEmpty()) {
                    plan.markConsumed(in);
                    return plan;
                }
            } catch (Throwable t) {
                LOGGER.debug("吸入处理：策略 {} 处理 {} 时异常，按未命中跳过", strategy.getClass().getSimpleName(), in, t);
            }
        }
        return null;
    }

    /**
     * 处理一批物品。
     *
     * @param passthrough 未被处理的物品回调（调用方按原逻辑入网/入背包）
     * @return 是否真的处理了至少一件（true = 已由处理结果替代原物）
     */
    public static boolean runBatch(List<ItemStack> batch, ProcessContext ctx, int mask,
                                   Consumer<ItemStack> passthrough) {
        if (batch == null || batch.isEmpty()) {
            return false;
        }
        if (ctx == null || ctx.net() == null || ctx.level() == null || ctx.level().isClientSide()
                || !ProcessFlags.hasAnyStrategy(mask)) {
            batch.forEach(passthrough);
            return false;
        }

        BatchPlan total = new BatchPlan();
        for (ItemStack in : batch) {
            if (in == null || in.isEmpty()) {
                continue;
            }
            BatchPlan one = planOne(in, ctx, mask);
            if (one != null) {
                total.mergeFrom(one);
            }
        }
        if (total.isEmpty()) {
            batch.forEach(passthrough);
            return false;
        }
        if (!NetIo.commit(ctx.net(), total)) {
            LOGGER.debug("吸入处理：整批预检/提交失败，原物全部放行");
            batch.forEach(passthrough);
            return false;
        }
        for (ItemStack in : batch) {
            if (in == null || in.isEmpty() || total.consumedItems().contains(in)) {
                continue;
            }
            passthrough.accept(in);
        }
        return true;
    }
}
