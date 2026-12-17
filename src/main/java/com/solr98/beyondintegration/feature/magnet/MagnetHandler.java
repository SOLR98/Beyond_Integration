package com.solr98.beyondintegration.feature.magnet;

import com.solr98.beyondintegration.feature.process.ItemProcessor;
import com.solr98.beyondintegration.feature.process.ProcessContext;
import com.solr98.beyondintegration.feature.process.ProcessFlags;
import com.wintercogs.beyonddimensions.api.dimensionnet.DimensionsNet;
import com.wintercogs.beyonddimensions.api.dimensionnet.UnifiedStorage;
import com.wintercogs.beyonddimensions.api.machine.MachineItem;
import com.wintercogs.beyonddimensions.api.machine.MachineSettings;
import com.wintercogs.beyonddimensions.api.storage.key.KeyAmount;
import com.wintercogs.beyonddimensions.api.storage.key.impl.FluidStackKey;
import com.wintercogs.beyonddimensions.api.storage.key.impl.ItemStackKey;
import com.wintercogs.beyonddimensions.common.init.BDFluids;
import com.wintercogs.beyonddimensions.common.init.BDMachineSettings;
import com.wintercogs.beyonddimensions.common.item.BaseMachineItem;
import com.wintercogs.beyonddimensions.common.item.NetMagnetItem;
import com.wintercogs.beyonddimensions.common.item.NetedItem;
import com.wintercogs.beyonddimensions.common.machine.setting.FilterMode;
import com.wintercogs.beyonddimensions.common.machine.setting.FuzzyMode;
import com.wintercogs.beyonddimensions.common.machine.setting.HopperFluidMode;
import com.wintercogs.beyonddimensions.common.machine.setting.HopperItemMode;
import com.wintercogs.beyonddimensions.common.machine.setting.HopperNBTMode;
import com.wintercogs.beyonddimensions.common.machine.setting.HopperXpMode;
import com.wintercogs.beyonddimensions.common.machine.setting.PickupTarget;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.stats.Stats;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidType;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.wrapper.PlayerMainInvWrapper;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 网络磁铁（{@code net_magnet_item}）的 BI 版实现：复制 BD 0.8 {@code NetMagnetItem.workContent}
 * 的收集逻辑（过滤槽 / 例外槽 / 拾取去向 / 模糊过滤 / 经验 / 流体），
 * 但「范围」与「频率」改为读取 BI 的两项可自定义数值设置：
 * <ul>
 *     <li>{@code bi_range}：半径（格，{-1}=整区块）——物品/经验/流体共用同一范围；</li>
 *     <li>{@code bi_interval}：每次工作间隔 tick——物品/流体共用同一频率。</li>
 * </ul>
 * 由 {@code NetMagnetItemMixin} 在 {@code workContent}/{@code getTicksPerWork} 的 HEAD 接管。
 */
public final class MagnetHandler {

    private MagnetHandler() {}

    /** 读取机器设置（物品不是 MachineItem 时返回空设置）。 */
    public static MachineSettings settings(ItemStack stack) {
        if (stack != null && stack.getItem() instanceof MachineItem mi) {
            return mi.settings(stack);
        }
        return MachineSettings.EMPTY;
    }

    /** 频率：每次工作间隔（tick）。 */
    public static int intervalTicks(ItemStack stack) {
        return settings(stack).get(MagnetMachineSettings.INTERVAL.get());
    }

    /** 每个工作周期执行：按自定义范围收集掉落物 / 经验球 / 源流体入网。 */
    public static void handle(ItemStack stack, Level level, Entity holder, int slotId, boolean isSelected) {
        if (level.isClientSide() || NetedItem.getNet(stack) == null) {
            return;
        }

        MachineSettings ms = settings(stack);
        FilterMode filterMode = ms.get(BDMachineSettings.FILTER.get());
        boolean fuzzy = ms.get(BDMachineSettings.FILTER_FUZZY.get()) == FuzzyMode.ENABLE;
        HopperItemMode hopperItemMode = ms.get(BDMachineSettings.COLLECT_ITEMS.get());
        HopperXpMode hopperXpMode = ms.get(BDMachineSettings.COLLECT_EXPERIENCE.get());
        HopperNBTMode hopperNBTMode = ms.get(BDMachineSettings.COLLECT_COMPONENTS.get());
        HopperFluidMode hopperFluidMode = ms.get(BDMachineSettings.COLLECT_FLUIDS.get());
        int radius = ms.get(MagnetMachineSettings.RANGE.get());

        List<KeyAmount> slots = BaseMachineItem.getFilterSlotsOrDefault(stack, List.of());
        List<KeyAmount> filterSlots = slots.subList(0, Math.min(NetMagnetItem.FILTER_SLOTS, slots.size()));
        List<KeyAmount> exceptionSlots = slots.subList(
                Math.min(NetMagnetItem.FILTER_SLOTS, slots.size()),
                Math.min(NetMagnetItem.capacity, slots.size()));

        AABB area = getSearchArea(radius, holder.getOnPos());
        DimensionsNet net = NetedItem.getNet(stack);
        UnifiedStorage storage = net.getUnifiedStorage();

        if (hopperItemMode == HopperItemMode.ALLOW) {
            PickupTarget target = ms.get(BDMachineSettings.PICKUP_TARGET.get());
            Player player = holder instanceof Player p ? p : null;
            // ① 先按过滤收集为批次；例外物品不参与处理，直接按原逻辑互换去向
            List<ItemStack> batch = new ArrayList<>();
            Map<ItemStack, ItemEntity> entityByStack = new IdentityHashMap<>();
            for (ItemEntity itemEntity : refreshItemEntityCache(hopperNBTMode, level, area)) {
                if (itemEntity == null || itemEntity.isRemoved()) {
                    continue;
                }
                ItemStackKey itemKey = new ItemStackKey(itemEntity.getItem());
                if (!filterMode.passes(filterSlots, itemKey, fuzzy)) {
                    continue;
                }
                boolean exception = FilterMode.WHITE.passes(exceptionSlots, itemKey, fuzzy);
                if (exception) {
                    pickUp(itemEntity, storage, player, target.opposite());
                    continue;
                }
                batch.add(itemEntity.getItem());
                entityByStack.put(itemEntity.getItem(), itemEntity);
            }
            if (!batch.isEmpty()) {
                // ② 整批处理：命中的物品消耗掉，未命中的按原逻辑入网/入背包
                ProcessContext ctx = new ProcessContext(level, net, holder, holder.getOnPos());
                int processMask = ProcessFlags.maskOf(ms);
                Set<ItemStack> leftovers = Collections.newSetFromMap(new IdentityHashMap<>());
                boolean processed = ItemProcessor.runBatch(batch, ctx, processMask, leftover -> {
                    leftovers.add(leftover);
                    ItemEntity ie = entityByStack.get(leftover);
                    if (ie != null && !ie.isRemoved()) {
                        pickUp(ie, storage, player, target);
                    }
                });
                if (processed) {
                    for (ItemStack in : batch) {
                        if (leftovers.contains(in)) {
                            continue;
                        }
                        ItemEntity ie = entityByStack.get(in);
                        if (ie != null && !ie.isRemoved()) {
                            ie.discard();
                        }
                    }
                }
            }
        }
        if (hopperXpMode == HopperXpMode.ALLOW) {
            collectXp(storage, level, area);
        }
        if (hopperFluidMode == HopperFluidMode.ALLOW) {
            fluidCollect(filterMode, filterSlots, fuzzy, storage, level, area);
        }
    }

    private static AABB getSearchArea(int radius, Vec3i pos) {
        return new AABB(
                pos.getX() - radius, pos.getY() - radius, pos.getZ() - radius,
                pos.getX() + radius, pos.getY() + radius, pos.getZ() + radius);
    }

    private static List<ItemEntity> refreshItemEntityCache(HopperNBTMode nbtMode, Level level, AABB area) {
        return level.getEntitiesOfClass(ItemEntity.class, area,
                e -> nbtMode != HopperNBTMode.DENY || !e.getItem().hasTag());
    }

    private static void collectXp(UnifiedStorage storage, Level level, AABB area) {
        FluidStackKey xpStack = new FluidStackKey(new FluidStack(BDFluids.XP_FLUID.source().get(), 1));
        for (ExperienceOrb orb : level.getEntitiesOfClass(ExperienceOrb.class, area, o -> true)) {
            if (orb == null || orb.isRemoved()) {
                continue;
            }
            int xp = orb.getValue();
            if (xp <= 0) {
                continue;
            }
            long xpFluid = xp * 20L;
            if (storage.insert(xpStack, xpFluid, true).isEmpty()) {
                orb.discard();
                storage.insert(xpStack, xpFluid, false);
            }
        }
    }

    /** 按去向收起掉落物：只送一处，或先送一处、放不下的再送另一处，放不下的留在地上。 */
    private static void pickUp(ItemEntity itemEntity, UnifiedStorage storage, @Nullable Player player, PickupTarget target) {
        ItemStack original = itemEntity.getItem();
        ItemStack left = original.copy();
        boolean inventoryOpen = player != null && !itemEntity.hasPickUpDelay();
        switch (target) {
            case NETWORK_ONLY -> left = intoNetwork(storage, left);
            case NETWORK_FIRST -> {
                left = intoNetwork(storage, left);
                if (inventoryOpen) {
                    left = intoInventory(player, left);
                }
            }
            case INVENTORY_FIRST -> {
                if (player != null && !inventoryOpen) {
                    return;
                }
                if (inventoryOpen) {
                    left = intoInventory(player, left);
                }
                left = intoNetwork(storage, left);
            }
            case INVENTORY_ONLY -> {
                if (!inventoryOpen) {
                    return;
                }
                left = intoInventory(player, left);
            }
        }

        int taken = original.getCount() - left.getCount();
        if (taken <= 0) {
            return;
        }
        ItemStack picked = original.copyWithCount(taken);
        if (left.isEmpty()) {
            itemEntity.discard();
        } else {
            itemEntity.setItem(left);
        }
        if (player != null) {
            ForgeEventFactory.firePlayerItemPickupEvent(player, itemEntity, picked);
            player.awardStat(Stats.ITEM_PICKED_UP.get(picked.getItem()), taken);
            player.onItemPickup(itemEntity);
        }
    }

    private static ItemStack intoInventory(Player player, ItemStack stack) {
        if (stack.isEmpty()) {
            return stack;
        }
        return ItemHandlerHelper.insertItemStacked(new PlayerMainInvWrapper(player.getInventory()), stack, false);
    }

    private static ItemStack intoNetwork(UnifiedStorage storage, ItemStack stack) {
        if (stack.isEmpty()) {
            return stack;
        }
        long left = storage.insert(new ItemStackKey(stack), stack.getCount(), false).amount();
        return stack.copyWithCount((int) left);
    }

    private static void fluidCollect(FilterMode filterMode, List<KeyAmount> filterSlots, boolean fuzzy,
                                     UnifiedStorage storage, Level level, AABB area) {
        int minX = Mth.floor(area.minX), minY = Mth.floor(area.minY), minZ = Mth.floor(area.minZ);
        int maxX = Mth.floor(area.maxX), maxY = Mth.floor(area.maxY), maxZ = Mth.floor(area.maxZ);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = minX; x <= maxX; ++x) {
            for (int y = minY; y <= maxY; ++y) {
                for (int z = minZ; z <= maxZ; ++z) {
                    pos.set(x, y, z);
                    FluidState fluidState = level.getFluidState(pos);
                    if (fluidState.isEmpty()) {
                        continue;
                    }
                    int amount = fluidState.isSource() ? FluidType.BUCKET_VOLUME : 0;
                    Fluid stillFluid = fluidState.getType();
                    if (stillFluid instanceof FlowingFluid ff) {
                        stillFluid = ff.getSource();
                    }
                    FluidStackKey fluidKey = new FluidStackKey(new FluidStack(stillFluid, 1));
                    if (!filterMode.passes(filterSlots, fluidKey, fuzzy)) {
                        continue;
                    }
                    if (!storage.insert(fluidKey, amount, true).isEmpty()) {
                        continue;
                    }
                    storage.insert(fluidKey, amount, false);
                    BlockState state = level.getBlockState(pos);
                    if (state.getBlock() instanceof BucketPickup pickup && !(state.getBlock() instanceof LiquidBlock)) {
                        pickup.pickupBlock(level, pos, state);
                    } else {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL_IMMEDIATE);
                    }
                }
            }
        }
    }
}
