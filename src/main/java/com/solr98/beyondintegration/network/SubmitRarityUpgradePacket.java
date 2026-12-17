package com.solr98.beyondintegration.network;

import com.solr98.beyondintegration.CommandConfig;
import com.solr98.beyondintegration.feature.enchant.merge.AffixUpgradePlanner;
import com.solr98.beyondintegration.feature.enchant.merge.AffixUpgradeService;
import com.solr98.beyondintegration.handler.NetMenuResolver;
import com.wintercogs.beyonddimensions.api.dimensionnet.DimensionsNet;
import com.wintercogs.beyonddimensions.api.dimensionnet.UnifiedStorage;
import com.wintercogs.beyonddimensions.api.storage.key.KeyAmount;
import com.wintercogs.beyonddimensions.api.storage.key.impl.ItemStackKey;
import dev.shadowsoffire.apotheosis.adventure.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.adventure.affix.salvaging.SalvagingMenu;
import dev.shadowsoffire.apotheosis.adventure.loot.LootRarity;
import dev.shadowsoffire.placebo.reload.DynamicHolder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * C2S：请求「稀有度升级」。
 *
 * <p>客户端提交：装备、目标稀有度序号、自选替换（旧词缀 → 新词缀）、自选新增列表。
 * 服务端把装备从网络里取出 1 件 → 执行升级（校验/扣材料）→ 成功则放回升级后的物品，失败原样放回并回一条提示。
 */
public class SubmitRarityUpgradePacket {

    private final ItemStack equipment;
    private final int rarityOrdinal;
    private final Map<ResourceLocation, ResourceLocation> picks;
    private final List<ResourceLocation> adds;

    public SubmitRarityUpgradePacket(ItemStack equipment, int rarityOrdinal,
                                     Map<ResourceLocation, ResourceLocation> picks,
                                     List<ResourceLocation> adds) {
        this.equipment = equipment == null ? ItemStack.EMPTY : equipment.copyWithCount(1);
        this.rarityOrdinal = rarityOrdinal;
        this.picks = picks == null ? Map.of() : Map.copyOf(picks);
        this.adds = adds == null ? List.of() : List.copyOf(adds);
    }

    public static void encode(SubmitRarityUpgradePacket msg, FriendlyByteBuf buf) {
        buf.writeItem(msg.equipment);
        buf.writeVarInt(msg.rarityOrdinal);
        buf.writeVarInt(msg.picks.size());
        for (Map.Entry<ResourceLocation, ResourceLocation> e : msg.picks.entrySet()) {
            buf.writeResourceLocation(e.getKey());
            buf.writeResourceLocation(e.getValue());
        }
        buf.writeVarInt(msg.adds.size());
        for (ResourceLocation id : msg.adds) {
            buf.writeResourceLocation(id);
        }
    }

    public static SubmitRarityUpgradePacket decode(FriendlyByteBuf buf) {
        ItemStack stack = buf.readItem();
        int ordinal = buf.readVarInt();
        int pickCount = buf.readVarInt();
        Map<ResourceLocation, ResourceLocation> picks = new HashMap<>();
        for (int i = 0; i < pickCount; i++) {
            picks.put(buf.readResourceLocation(), buf.readResourceLocation());
        }
        int addCount = buf.readVarInt();
        List<ResourceLocation> adds = new ArrayList<>();
        for (int i = 0; i < addCount; i++) {
            adds.add(buf.readResourceLocation());
        }
        return new SubmitRarityUpgradePacket(stack, ordinal, picks, adds);
    }

    public static void handle(SubmitRarityUpgradePacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null || msg.equipment.isEmpty()) {
                return;
            }
            DimensionsNet net = NetMenuResolver.resolve(player);
            if (net == null) {
                return;
            }
            UnifiedStorage storage = net.getUnifiedStorage();
            ItemStackKey oldKey = new ItemStackKey(msg.equipment);
            KeyAmount taken = storage.extract(oldKey, 1, false, false);
            if (taken.amount() < 1) {
                player.displayClientMessage(
                        Component.translatable("gui.beyond_integration.merge.fail.no_item"),
                        false);
                return;
            }
            // 序号 -1 = 清除稀有度：回收旧词缀材料后删掉 affix_data 里的稀有度/词缀/名字
            if (msg.rarityOrdinal < 0) {
                ItemStack cleared = msg.equipment.copy();
                AffixUpgradeService.Outcome clearedOutcome =
                        AffixUpgradeService.clear(player, storage, cleared);
                storage.insert(new ItemStackKey(cleared), 1, false);
                player.displayClientMessage(clearedOutcome.message(), false);
                return;
            }
            DynamicHolder<LootRarity> target = AffixUpgradePlanner.byOrdinal(msg.rarityOrdinal);
            if (target == null) {
                storage.insert(oldKey, 1, false);
                player.displayClientMessage(
                        Component.translatable("gui.beyond_integration.merge.fail.no_rarity"),
                        false);
                return;
            }
            ItemStack working = msg.equipment.copy();
            // 先回收旧词缀（拆解成稀有度材料放回网络），再赋予新稀有度
            salvage(player, storage, working);
            AffixUpgradeService.Outcome outcome = AffixUpgradeService.upgrade(
                    net, working, target.get(), msg.picks, msg.adds, player.getRandom());
            if (outcome.ok()) {
                storage.insert(new ItemStackKey(working), 1, false);
            } else {
                // 失败：原样放回
                storage.insert(oldKey, 1, false);
            }
            player.displayClientMessage(outcome.message(), false);
        });
        ctx.get().setPacketHandled(true);
    }

    /** 按配置把旧词缀拆解成稀有度材料并放回网络（可关）。 */
    private static void salvage(ServerPlayer player, UnifiedStorage storage, ItemStack working) {
        if (!CommandConfig.absorbMergeSalvageOnRarity() || !AffixHelper.hasAffixes(working)) {
            return;
        }
        try {
            List<ItemStack> salvaged = SalvagingMenu.salvageItem(player.level(), working.copyWithCount(1));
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
}
