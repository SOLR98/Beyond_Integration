package com.solr98.beyondintegration.network;

import com.solr98.beyondintegration.feature.enchant.EnchantMergeService;
import com.solr98.beyondintegration.handler.NetMenuResolver;
import com.wintercogs.beyonddimensions.api.dimensionnet.DimensionsNet;
import com.wintercogs.beyonddimensions.api.storage.key.impl.ItemStackKey;
import com.wintercogs.beyonddimensions.common.menu.BDBaseMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

/**
 * C2S：提交「附魔合并」选择。
 * <p>两种来源（{@link #SOURCE_NETWORK} / {@link #SOURCE_SLOT}）：
 * <ul>
 *   <li>网络里的装备：带 {@code equipment}，服务端从网络取出、合并、回插网络；</li>
 *   <li>玩家背包 / 快捷栏槽位：带 {@code slotIndex}，服务端<b>按槽位取物</b>（不信任客户端装备）、合并后写回该槽位。</li>
 * </ul>
 * 服务端重新扫描网络并校验库存/费用，执行后回推新的 {@link EnchantMergeStatePacket} 与一条结果消息。
 */
public record SubmitEnchantMergePacket(int source, int slotIndex, ItemStack equipment,
                                       List<EnchantMergeService.Selection> selections)
        implements CustomPacketPayload {

    public static final int SOURCE_NETWORK = 0;
    public static final int SOURCE_SLOT = 1;

    public static final Type<SubmitEnchantMergePacket> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath("beyond_integration", "submit_enchant_merge"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SubmitEnchantMergePacket> STREAM_CODEC =
            new StreamCodec<>() {
                @Override
                public SubmitEnchantMergePacket decode(RegistryFriendlyByteBuf buf) {
                    int source = buf.readVarInt();
                    int slotIndex = buf.readVarInt();
                    ItemStack stack = ItemStack.OPTIONAL_STREAM_CODEC.decode(buf);
                    int n = buf.readVarInt();
                    List<EnchantMergeService.Selection> list = new ArrayList<>(Math.max(0, n));
                    for (int i = 0; i < n; i++) {
                        list.add(new EnchantMergeService.Selection(buf.readVarInt(), buf.readVarInt()));
                    }
                    return new SubmitEnchantMergePacket(source, slotIndex,
                            stack == null || stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1), list);
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, SubmitEnchantMergePacket msg) {
                    buf.writeVarInt(msg.source());
                    buf.writeVarInt(msg.slotIndex());
                    ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, msg.equipment());
                    buf.writeVarInt(msg.selections().size());
                    for (EnchantMergeService.Selection s : msg.selections()) {
                        buf.writeVarInt(s.enchId());
                        buf.writeVarInt(s.level());
                    }
                }
            };

    /** 网络里的装备（构造）。 */
    public static SubmitEnchantMergePacket ofNetwork(ItemStack stack, List<EnchantMergeService.Selection> selections) {
        return new SubmitEnchantMergePacket(SOURCE_NETWORK, -1,
                stack == null || stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1), selections);
    }

    /** 玩家槽位（构造）。 */
    public static SubmitEnchantMergePacket ofSlot(int slotIndex, List<EnchantMergeService.Selection> selections) {
        return new SubmitEnchantMergePacket(SOURCE_SLOT, slotIndex, ItemStack.EMPTY, selections);
    }

    public static void handle(final SubmitEnchantMergePacket packet, final IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            DimensionsNet net = NetMenuResolver.resolve(player);
            if (net == null) return;

            EnchantMergeService.Outcome outcome;
            ItemStack scanned;

            if (packet.source() == SOURCE_SLOT) {
                if (!(player.containerMenu instanceof BDBaseMenu base)) return;
                if (packet.slotIndex() < 0 || packet.slotIndex() >= base.slots.size()) return;
                Slot slot = base.getSlot(packet.slotIndex());
                ItemStack item = slot.getItem();
                if (item.isEmpty() || !EnchantMergeService.canMerge(item)) {
                    player.sendSystemMessage(Component.translatable(
                            "message.beyond_integration.enchant_merge.invalid"));
                    return;
                }
                ItemStack[] result = new ItemStack[1];
                outcome = EnchantMergeService.mergeSlot(net, item, packet.selections(), result);
                if (outcome.ok() && result[0] != null) {
                    slot.set(result[0]);
                    slot.setChanged();
                    scanned = result[0].copy();
                } else {
                    scanned = item.copy();
                }
            } else {
                if (packet.equipment().isEmpty()) return;
                outcome = EnchantMergeService.merge(
                        net, new ItemStackKey(packet.equipment().copyWithCount(1)), packet.selections());
                scanned = packet.equipment();
            }

            if (outcome.messageKey() != null) {
                player.sendSystemMessage(Component.translatable(outcome.messageKey()));
            }
            EnchantMergeStatePacket.sendTo(player, net, scanned);
        });
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
