package com.solr98.beyondintegration.network;

import com.solr98.beyondintegration.feature.enchant.EnchantMergeService;
import com.solr98.beyondintegration.handler.NetMenuResolver;
import com.wintercogs.beyonddimensions.api.dimensionnet.DimensionsNet;
import com.wintercogs.beyonddimensions.api.storage.key.impl.ItemStackKey;
import com.wintercogs.beyonddimensions.common.menu.BDBaseMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * C2S：提交「附魔合并」选择。
 * <p>两种来源（{@link #SOURCE_NETWORK} / {@link #SOURCE_SLOT}）：
 * <ul>
 *   <li>网络里的装备：带 {@code equipment}，服务端从网络取出、合并、回插网络；</li>
 *   <li>玩家背包 / 快捷栏槽位：带 {@code slotIndex}，服务端**按槽位取物品**（不信任客户端装备）、合并后写回该槽位。</li>
 * </ul>
 * 服务端重新扫描网络并校验库存/费用，执行后回推新的 {@link EnchantMergeStatePacket} 与一条结果消息。
 */
public class SubmitEnchantMergePacket {

    public static final int SOURCE_NETWORK = 0;
    public static final int SOURCE_SLOT = 1;

    private final int source;
    private final int slotIndex;
    private final ItemStack equipment;
    private final List<EnchantMergeService.Selection> selections;

    /** 网络里的装备（旧构造，兼容）。 */
    public SubmitEnchantMergePacket(ItemStack equipment, List<EnchantMergeService.Selection> selections) {
        this(SOURCE_NETWORK, -1, equipment, selections);
    }

    public SubmitEnchantMergePacket(int source, int slotIndex, ItemStack equipment,
                                    List<EnchantMergeService.Selection> selections) {
        this.source = source;
        this.slotIndex = slotIndex;
        this.equipment = equipment == null ? ItemStack.EMPTY : equipment.copyWithCount(1);
        this.selections = List.copyOf(selections == null ? List.of() : selections);
    }

    public static void encode(SubmitEnchantMergePacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.source);
        buf.writeVarInt(msg.slotIndex);
        buf.writeItem(msg.equipment);
        buf.writeVarInt(msg.selections.size());
        for (EnchantMergeService.Selection s : msg.selections) {
            buf.writeVarInt(s.enchId());
            buf.writeVarInt(s.level());
        }
    }

    public static SubmitEnchantMergePacket decode(FriendlyByteBuf buf) {
        int source = buf.readVarInt();
        int slotIndex = buf.readVarInt();
        ItemStack stack = buf.readItem();
        int n = buf.readVarInt();
        List<EnchantMergeService.Selection> list = new ArrayList<>(Math.max(0, n));
        for (int i = 0; i < n; i++) {
            list.add(new EnchantMergeService.Selection(buf.readVarInt(), buf.readVarInt()));
        }
        return new SubmitEnchantMergePacket(source, slotIndex, stack, list);
    }

    public static void handle(SubmitEnchantMergePacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;
            DimensionsNet net = NetMenuResolver.resolve(player);
            if (net == null) return;

            EnchantMergeService.Outcome outcome;
            ItemStack scanned;

            if (msg.source == SOURCE_SLOT) {
                // 背包 / 快捷栏槽位：服务端按槽位取物，合并后写回
                if (!(player.containerMenu instanceof BDBaseMenu base)) return;
                if (msg.slotIndex < 0 || msg.slotIndex >= base.slots.size()) return;
                Slot slot = base.getSlot(msg.slotIndex);
                ItemStack item = slot.getItem();
                if (item.isEmpty() || !EnchantMergeService.canMerge(item)) {
                    player.sendSystemMessage(Component.translatable(
                            "message.beyond_integration.enchant_merge.invalid"));
                    return;
                }
                ItemStack[] result = new ItemStack[1];
                outcome = EnchantMergeService.mergeSlot(net, item, msg.selections, result);
                if (outcome.ok() && result[0] != null) {
                    slot.set(result[0]);
                    slot.setChanged();
                    scanned = result[0].copy();
                } else {
                    scanned = item.copy();
                }
            } else {
                if (msg.equipment.isEmpty()) return;
                outcome = EnchantMergeService.merge(
                        net, new ItemStackKey(msg.equipment.copyWithCount(1)), msg.selections);
                scanned = msg.equipment;
            }

            if (outcome.messageKey() != null) {
                player.sendSystemMessage(Component.translatable(outcome.messageKey()));
            }
            EnchantMergeStatePacket.sendTo(player, net, scanned);
        });
        ctx.get().setPacketHandled(true);
    }
}
