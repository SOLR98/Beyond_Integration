package com.solr98.beyondintegration.network;

import com.solr98.beyondintegration.feature.enchant.merge.GemSocketService;
import com.solr98.beyondintegration.handler.NetMenuResolver;
import com.wintercogs.beyonddimensions.api.dimensionnet.DimensionsNet;
import com.wintercogs.beyonddimensions.api.dimensionnet.UnifiedStorage;
import com.wintercogs.beyonddimensions.api.storage.key.KeyAmount;
import com.wintercogs.beyonddimensions.api.storage.key.impl.ItemStackKey;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** C2S：把网络里的一颗宝石镶嵌进装备的空插槽。 */
public class SubmitGemSocketPacket {

    private final ItemStack equipment;
    private final ItemStack gem;

    public SubmitGemSocketPacket(ItemStack equipment, ItemStack gem) {
        this.equipment = equipment == null ? ItemStack.EMPTY : equipment.copyWithCount(1);
        this.gem = gem == null ? ItemStack.EMPTY : gem.copyWithCount(1);
    }

    public static void encode(SubmitGemSocketPacket msg, FriendlyByteBuf buf) {
        buf.writeItem(msg.equipment);
        buf.writeItem(msg.gem);
    }

    public static SubmitGemSocketPacket decode(FriendlyByteBuf buf) {
        return new SubmitGemSocketPacket(buf.readItem(), buf.readItem());
    }

    public static void handle(SubmitGemSocketPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null || msg.equipment.isEmpty() || msg.gem.isEmpty()) {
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
            GemSocketService.Outcome outcome = GemSocketService.socket(net, working, msg.gem);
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
