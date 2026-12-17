package com.solr98.beyondintegration.network;

import com.solr98.beyondintegration.client.EnchantMergeClientState;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * S2C：服务端下发的稀有度掷骰种子。客户端用它本地重算镶孔，与服务端结果一致。
 */
public class RarityRollPacket {

    private final long seed;
    private final int rarityOrdinal;

    public RarityRollPacket(long seed, int rarityOrdinal) {
        this.seed = seed;
        this.rarityOrdinal = rarityOrdinal;
    }

    public static void encode(RarityRollPacket msg, FriendlyByteBuf buf) {
        buf.writeLong(msg.seed);
        buf.writeVarInt(msg.rarityOrdinal);
    }

    public static RarityRollPacket decode(FriendlyByteBuf buf) {
        return new RarityRollPacket(buf.readLong(), buf.readVarInt());
    }

    public static void handle(RarityRollPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> EnchantMergeClientState.setRollSeed(msg.seed, msg.rarityOrdinal));
        ctx.get().setPacketHandled(true);
    }
}
