package com.solr98.beyondintegration.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * C2S：请求一次「稀有度掷骰种子」。
 *
 * <p>客户端在计划里选定目标稀有度后，向服务端要一个种子；服务端用同一个种子算镶孔与随机词缀，
 * 客户端本地预览的结果就与服务端完全一致（不再出现「预览 2 孔、实际 3 孔」）。
 * 提交时把种子带回（见 {@link SubmitApothBatchPacket}）。
 */
public class RequestRarityRollPacket {

    private final int rarityOrdinal;

    public RequestRarityRollPacket(int rarityOrdinal) {
        this.rarityOrdinal = rarityOrdinal;
    }

    public static void encode(RequestRarityRollPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.rarityOrdinal);
    }

    public static RequestRarityRollPacket decode(FriendlyByteBuf buf) {
        return new RequestRarityRollPacket(buf.readVarInt());
    }

    public static void handle(RequestRarityRollPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) {
                return;
            }
            long seed = player.getRandom().nextLong();
            PacketHandler.sendToPlayer(player, new RarityRollPacket(seed, msg.rarityOrdinal));
        });
        ctx.get().setPacketHandled(true);
    }
}
