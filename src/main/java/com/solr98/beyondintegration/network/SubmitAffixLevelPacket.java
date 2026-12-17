package com.solr98.beyondintegration.network;

import com.solr98.beyondintegration.feature.enchant.merge.AffixLevelUpService;
import com.solr98.beyondintegration.handler.NetMenuResolver;
import com.wintercogs.beyonddimensions.api.dimensionnet.DimensionsNet;
import com.wintercogs.beyonddimensions.api.dimensionnet.UnifiedStorage;
import com.wintercogs.beyonddimensions.api.storage.key.KeyAmount;
import com.wintercogs.beyonddimensions.api.storage.key.impl.ItemStackKey;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** C2S：升级某一条神化词缀的等级（+0.25，消耗强化符）。 */
public class SubmitAffixLevelPacket {

    private final ItemStack equipment;
    private final ResourceLocation affixId;

    public SubmitAffixLevelPacket(ItemStack equipment, ResourceLocation affixId) {
        this.equipment = equipment == null ? ItemStack.EMPTY : equipment.copyWithCount(1);
        this.affixId = affixId;
    }

    public static void encode(SubmitAffixLevelPacket msg, FriendlyByteBuf buf) {
        buf.writeItem(msg.equipment);
        buf.writeResourceLocation(msg.affixId);
    }

    public static SubmitAffixLevelPacket decode(FriendlyByteBuf buf) {
        return new SubmitAffixLevelPacket(buf.readItem(), buf.readResourceLocation());
    }

    public static void handle(SubmitAffixLevelPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null || msg.equipment.isEmpty() || msg.affixId == null) {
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
                        Component.translatable("gui.beyond_integration.merge.fail.no_item"), false);
                return;
            }
            ItemStack working = msg.equipment.copy();
            AffixLevelUpService.Outcome outcome =
                    AffixLevelUpService.upgrade(net, working, msg.affixId);
            if (outcome.ok()) {
                storage.insert(new ItemStackKey(working), 1, false);
            } else {
                storage.insert(oldKey, 1, false);
            }
            player.displayClientMessage(outcome.message(), false);
        });
        ctx.get().setPacketHandled(true);
    }
}
