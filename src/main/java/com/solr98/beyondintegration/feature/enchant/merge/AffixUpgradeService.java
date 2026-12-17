package com.solr98.beyondintegration.feature.enchant.merge;

import com.solr98.beyondintegration.CommandConfig;
import com.wintercogs.beyonddimensions.api.dimensionnet.DimensionsNet;
import com.wintercogs.beyonddimensions.api.dimensionnet.UnifiedStorage;
import com.wintercogs.beyonddimensions.api.storage.key.KeyAmount;
import com.wintercogs.beyonddimensions.api.storage.key.impl.ItemStackKey;
import dev.shadowsoffire.apotheosis.adventure.Adventure;
import dev.shadowsoffire.apotheosis.adventure.affix.Affix;
import dev.shadowsoffire.apotheosis.adventure.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.adventure.affix.AffixInstance;
import dev.shadowsoffire.apotheosis.adventure.affix.AffixRegistry;
import dev.shadowsoffire.apotheosis.adventure.affix.AffixType;
import dev.shadowsoffire.apotheosis.adventure.affix.salvaging.SalvagingMenu;
import dev.shadowsoffire.apotheosis.adventure.loot.LootCategory;
import dev.shadowsoffire.apotheosis.adventure.loot.LootRarity;
import dev.shadowsoffire.apotheosis.adventure.loot.RarityRegistry;
import dev.shadowsoffire.apotheosis.adventure.socket.SocketHelper;
import dev.shadowsoffire.apotheosis.adventure.socket.SocketedGems;
import dev.shadowsoffire.apotheosis.adventure.socket.gem.GemInstance;
import dev.shadowsoffire.apotheosis.adventure.socket.gem.GemItem;
import dev.shadowsoffire.placebo.reload.DynamicHolder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 稀有度升级执行器（服务端）：校验费用 → 处理不兼容词缀（按 {@link AffixAddMode}）→
 * 写入新稀有度与词缀表。所有失败路径都不改物品、不扣材料。
 */
public final class AffixUpgradeService {

    /**
     * @param ok       是否成功
     * @param message  给玩家看的提示（成功/失败都有）
     * @param replaced 被替换的不兼容词缀数
     * @param added    新增的词缀数
     */
    public record Outcome(boolean ok, Component message, int replaced, int added) {
    }

    private AffixUpgradeService() {
    }

    /**
     * 执行一次稀有度升级。
     *
     * @param picks 自选替换：旧词缀 id → 新词缀 id；随机/禁用模式下可为空
     * @param adds  自选新增：希望新增的词缀 id 列表；随机模式下忽略
     */
    public static Outcome upgrade(DimensionsNet net, ItemStack stack, LootRarity target,
                                  Map<ResourceLocation, ResourceLocation> picks,
                                  List<ResourceLocation> adds, RandomSource random) {
        if (net == null || stack == null || stack.isEmpty()) {
            return fail("gui.beyond_integration.merge.fail.no_item");
        }
        if (target == null) {
            return fail("gui.beyond_integration.merge.fail.no_rarity");
        }
        DynamicHolder<LootRarity> current = AffixHelper.getRarity(stack);
        if (!current.isBound() || !AffixHelper.hasAffixes(stack)) {
            return fail("gui.beyond_integration.merge.fail.not_affixed");
        }
        boolean downgrade = target.ordinal() < current.get().ordinal();
        if (target.ordinal() == current.get().ordinal()) {
            return fail("gui.beyond_integration.merge.fail.not_higher");
        }

        AffixAddMode mode = CommandConfig.absorbMergeAffixAddMode();
        List<AffixInstance> broken = AffixUpgradePlanner.incompatible(stack, target);
        List<AffixUpgradePlanner.Option> candidates = AffixUpgradePlanner.candidates(stack, target);

        // 1) 解析不兼容词缀的替换项：升级时 SELECT 模式下每条都必须给出同类型的合法候选，
        //    否则整次升级拒绝（不能静默丢掉失效词缀）。降级时这些词缀直接移除，不需要替换。
        Map<ResourceLocation, ResourceLocation> resolved = new HashMap<>();
        for (AffixInstance inst : broken) {
            if (downgrade) {
                continue;
            }
            ResourceLocation oldId = inst.affix().getId();
            AffixType type = inst.affix().get().getType();
            ResourceLocation chosen = picks == null ? null : picks.get(oldId);
            if (chosen != null && isValidChoice(candidates, chosen, type)) {
                resolved.put(oldId, chosen);
                continue;
            }
            if (mode == AffixAddMode.SELECT) {
                return new Outcome(false,
                        AffixUpgradePreview.blockedMessage(broken.size()), 0, 0);
            }
            if (mode == AffixAddMode.RANDOM) {
                ResourceLocation randomPick = pickRandom(stack, candidates, type, random);
                if (randomPick != null) {
                    resolved.put(oldId, randomPick);
                }
            }
        }

        // 2) 规划新增
        int max = Math.min(CommandConfig.absorbMergeAffixAddMax(), affixRuleCount(target));
        int currentCount = AffixUpgradePlanner.affixCount(stack) - broken.size() + resolved.size();
        List<ResourceLocation> additions = new ArrayList<>();
        if (!downgrade && mode != AffixAddMode.DISABLED && adds != null) {
            for (ResourceLocation id : adds) {
                if (additions.size() >= 1) {
                    break; // 每次升级最多新增 1 条
                }
                if (isValidChoice(candidates, id, null) && !additions.contains(id)
                        && currentCount + additions.size() < max) {
                    additions.add(id);
                }
            }
        }
        if (!downgrade && mode == AffixAddMode.RANDOM && currentCount < max) {
            ResourceLocation randomId = pickRandom(stack, candidates, null, random);
            if (randomId != null && !resolved.containsValue(randomId)) {
                additions.add(randomId);
            }
        }

        // 3) 费用：降级不收费；镶孔减少时超出部分的宝石按配置收摘除符石
        SocketedGems oldGems = SocketHelper.getGems(stack);
        int oldSockets = SocketHelper.getSockets(stack);
        int rolled = rollSockets(target, random);
        int newSockets = downgrade ? rolled : Math.max(rolled, oldSockets);
        int excess = Math.max(0, countValidGems(oldGems) - newSockets);

        int upgradeMats = CommandConfig.absorbMergeRarityUpgradeMaterials();
        int addMats = CommandConfig.absorbMergeAffixAddMaterials();
        Item targetMaterial = target.getMaterial();
        Item currentMaterial = current.get().getMaterial();
        long targetCost = downgrade ? 0 : upgradeMats;
        long currentCost = downgrade ? 0 : (long) addMats * additions.size();
        boolean requireSigil = CommandConfig.absorbMergeRequireSigil();
        List<ItemStackKey> costKeys = new ArrayList<>();
        List<Long> costAmounts = new ArrayList<>();
        if (targetCost > 0 && targetMaterial != null) {
            costKeys.add(new ItemStackKey(new ItemStack(targetMaterial)));
            costAmounts.add(targetCost);
        }
        if (currentCost > 0 && currentMaterial != null) {
            costKeys.add(new ItemStackKey(new ItemStack(currentMaterial)));
            costAmounts.add(currentCost);
        }
        if (!downgrade && requireSigil) {
            costKeys.add(new ItemStackKey(new ItemStack(Adventure.Items.SIGIL_OF_ENHANCEMENT.get())));
            costAmounts.add(1L);
        }
        if (excess > 0 && CommandConfig.absorbMergeUnsocketSigil()) {
            costKeys.add(new ItemStackKey(new ItemStack(Adventure.Items.SIGIL_OF_WITHDRAWAL.get())));
            costAmounts.add((long) excess);
        }

        UnifiedStorage storage = net.getUnifiedStorage();
        for (int i = 0; i < costKeys.size(); i++) {
            KeyAmount got = storage.extract(costKeys.get(i), costAmounts.get(i), true, false);
            if (got.amount() < costAmounts.get(i)) {
                return fail("gui.beyond_integration.merge.fail.materials");
            }
        }
        for (int i = 0; i < costKeys.size(); i++) {
            if (storage.extract(costKeys.get(i), costAmounts.get(i), false, false).amount() < costAmounts.get(i)) {
                return fail("gui.beyond_integration.merge.fail.materials");
            }
        }

        // 4) 组装新词缀表（保留兼容项等级，替换项沿用原等级）
        Map<DynamicHolder<? extends Affix>, AffixInstance> next = new LinkedHashMap<>();
        for (AffixInstance inst : AffixHelper.getAffixes(stack).values()) {
            if (!inst.isValid()) {
                continue;
            }
            if (broken.contains(inst)) {
                ResourceLocation chosen = resolved.get(inst.affix().getId());
                if (chosen != null) {
                    DynamicHolder<Affix> newAffix = AffixRegistry.INSTANCE.holder(chosen);
                    next.put(newAffix, new AffixInstance(newAffix, stack, holder(target), inst.level()));
                }
                continue;
            }
            next.put(inst.affix(), inst);
        }
        for (ResourceLocation id : additions) {
            DynamicHolder<Affix> affix = AffixRegistry.INSTANCE.holder(id);
            float level = random == null ? 0.5F : random.nextFloat();
            next.put(affix, new AffixInstance(affix, stack, holder(target), level));
        }

        // 5) 写入
        AffixHelper.setRarity(stack, target);
        AffixHelper.setAffixes(stack, next);
        if (newSockets > 0) {
            SocketHelper.setSockets(stack, Math.min(newSockets, 16));
        }
        trimGems(stack, storage, newSockets, oldGems);

        return new Outcome(true,
                AffixUpgradePreview.successMessage(RarityRegistry.INSTANCE.getKey(target).toString(),
                        resolved.size(), additions.size()),
                resolved.size(), additions.size());
    }

    /**
     * 给没有稀有度的普通物品赋予稀有度与一组词缀（面板「计划」里随机生成、玩家可替换的那份）。
     * 词缀会按目标稀有度与装备类别再校验一次，不合法的直接丢弃。
     *
     * @param affixIds 要写入的词缀；为 null 时只写稀有度与插槽
     * @param sockets  按稀有度规则生成的镶孔数（限制在 0–16）
     */
    public static Outcome assignRarity(DimensionsNet net, ItemStack stack, LootRarity target,
                                       List<ResourceLocation> affixIds, int sockets, RandomSource random) {
        if (net == null || stack == null || stack.isEmpty()) {
            return fail("gui.beyond_integration.merge.fail.no_item");
        }
        if (target == null) {
            return fail("gui.beyond_integration.merge.fail.no_rarity");
        }
        LootCategory cat = LootCategory.forItem(stack);
        if (cat.isNone()) {
            return fail("gui.beyond_integration.merge.fail.not_upgradable");
        }

        Map<DynamicHolder<? extends Affix>, AffixInstance> next = new LinkedHashMap<>();
        int limit = affixRuleCount(target);
        if (affixIds != null) {
            for (ResourceLocation id : affixIds) {
                if (next.size() >= limit) {
                    break;
                }
                DynamicHolder<Affix> holder = AffixRegistry.INSTANCE.holder(id);
                if (!holder.isBound() || next.containsKey(holder)) {
                    continue;
                }
                if (!holder.get().canApplyTo(stack, cat, target)) {
                    continue;
                }
                next.put(holder, new AffixInstance(holder, stack, holder(target), 0.5F));
            }
        }

        // 费用与升级一致：目标稀有度材料 + 可选强化符
        int upgradeMats = CommandConfig.absorbMergeRarityUpgradeMaterials();
        boolean requireSigil = CommandConfig.absorbMergeRequireSigil();
        Item targetMaterial = target.getMaterial();
        List<ItemStackKey> costKeys = new ArrayList<>();
        List<Long> costAmounts = new ArrayList<>();
        if (upgradeMats > 0 && targetMaterial != null) {
            costKeys.add(new ItemStackKey(new ItemStack(targetMaterial)));
            costAmounts.add((long) upgradeMats);
        }
        if (requireSigil) {
            costKeys.add(new ItemStackKey(new ItemStack(Adventure.Items.SIGIL_OF_ENHANCEMENT.get())));
            costAmounts.add(1L);
        }
        UnifiedStorage storage = net.getUnifiedStorage();
        for (int i = 0; i < costKeys.size(); i++) {
            if (storage.extract(costKeys.get(i), costAmounts.get(i), true, false).amount() < costAmounts.get(i)) {
                return fail("gui.beyond_integration.merge.fail.materials");
            }
        }
        for (int i = 0; i < costKeys.size(); i++) {
            if (storage.extract(costKeys.get(i), costAmounts.get(i), false, false).amount() < costAmounts.get(i)) {
                return fail("gui.beyond_integration.merge.fail.materials");
            }
        }

        AffixHelper.setRarity(stack, target);
        AffixHelper.setAffixes(stack, next);
        int rolled = rollSockets(target, random);
        if (rolled > 0) {
            SocketHelper.setSockets(stack, Math.min(rolled, 16));
        }
        return new Outcome(true,
                AffixUpgradePreview.successMessage(RarityRegistry.INSTANCE.getKey(target).toString(),
                        0, next.size()),
                0, next.size());
    }

    /**
     * 该稀有度的词缀规则条数（不含镶孔与耐久规则），也就是这个稀有度最多能有多少条词缀。
     * <p>赋稀有度、升级补足与手动添加都用它做上限，避免普通物品被塞进超过目标稀有度的词缀数。
     */
    private static int affixRuleCount(LootRarity target) {
        int count = 0;
        for (LootRarity.LootRule rule : target.getRules()) {
            if (rule.type() != AffixType.SOCKET && rule.type() != AffixType.DURABILITY) {
                count++;
            }
        }
        return count;
    }

    /**
     * 按目标稀有度的 socket 规则掷骰（每条规则按 chance 各掷一次），与自然掉落一致。
     * <p>只用于「赋稀有度」；升级/降级时的孔数规则见 {@code upgrade}（升级取 max，降级可能减少）。
     */
    private static int rollSockets(LootRarity target, RandomSource random) {
        int rolled = 0;
        RandomSource rng = random == null ? RandomSource.create() : random;
        for (LootRarity.LootRule rule : target.getRules()) {
            if (rule.type() == AffixType.SOCKET && rng.nextFloat() <= rule.chance()) {
                rolled++;
            }
        }
        return rolled;
    }

    private static int countValidGems(SocketedGems gems) {
        int used = 0;
        for (GemInstance inst : gems) {
            if (inst != null && inst.isValid()) {
                used++;
            }
        }
        return used;
    }

    /**
     * 镶孔减少后处理超出的宝石：保留前 {@code newSockets} 颗，其余摘除并放回网络。
     * 摘除的宝石会去掉唯一标识（{@code GemItem.UUID_ARRAY}），恢复为可再次镶嵌的普通宝石。
     */
    private static void trimGems(ItemStack stack, UnifiedStorage storage, int newSockets, SocketedGems oldGems) {
        if (countValidGems(oldGems) <= newSockets) {
            return;
        }
        List<GemInstance> keep = new ArrayList<>();
        List<ItemStack> removed = new ArrayList<>();
        for (GemInstance inst : oldGems) {
            if (inst == null || !inst.isValid()) {
                continue;
            }
            if (keep.size() < newSockets) {
                keep.add(inst);
            } else {
                removed.add(inst.gemStack());
            }
        }
        SocketHelper.setGems(stack, new SocketedGems(keep));
        for (ItemStack gem : removed) {
            ItemStack copy = gem.copyWithCount(1);
            copy.removeTagKey(GemItem.UUID_ARRAY);
            storage.insert(new ItemStackKey(copy), 1, false);
        }
    }

    /** 清除稀有度与全部词缀（物品变回普通物品）；按配置回收旧词缀材料。 */
    public static Outcome clear(ServerPlayer player, UnifiedStorage storage, ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return fail("gui.beyond_integration.merge.fail.no_item");
        }
        if (CommandConfig.absorbMergeSalvageOnRarity() && AffixHelper.hasAffixes(stack)) {
            try {
                List<ItemStack> salvaged = SalvagingMenu.salvageItem(player.level(), stack.copyWithCount(1));
                if (salvaged != null) {
                    for (ItemStack s : salvaged) {
                        if (s != null && !s.isEmpty()) {
                            storage.insert(new ItemStackKey(s), s.getCount(), false);
                        }
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        CompoundTag afxData = stack.getTagElement(AffixHelper.AFFIX_DATA);
        if (afxData != null) {
            afxData.remove(AffixHelper.RARITY);
            afxData.remove(AffixHelper.AFFIXES);
            afxData.remove(AffixHelper.NAME);
            if (afxData.isEmpty()) {
                stack.removeTagKey(AffixHelper.AFFIX_DATA);
            }
        }
        return new Outcome(true,
                Component.translatable("gui.beyond_integration.merge.rarity_cleared"), 0, 0);
    }

    private static boolean isValidChoice(List<AffixUpgradePlanner.Option> candidates,
                                         ResourceLocation id, AffixType requiredType) {
        for (AffixUpgradePlanner.Option option : candidates) {
            if (option.id().equals(id)) {
                return requiredType == null || option.type() == requiredType;
            }
        }
        return false;
    }

    private static ResourceLocation pickRandom(ItemStack stack, List<AffixUpgradePlanner.Option> candidates,
                                              AffixType type, RandomSource random) {
        List<AffixUpgradePlanner.Option> pool = new ArrayList<>();
        for (AffixUpgradePlanner.Option option : candidates) {
            if (type == null || option.type() == type) {
                pool.add(option);
            }
        }
        if (pool.isEmpty()) {
            return null;
        }
        int index = random == null ? 0 : random.nextInt(pool.size());
        return pool.get(index).id();
    }

    private static DynamicHolder<LootRarity> holder(LootRarity rarity) {
        return RarityRegistry.INSTANCE.holder(rarity);
    }

    private static Outcome fail(String key) {
        return new Outcome(false, Component.translatable(key), 0, 0);
    }
}
