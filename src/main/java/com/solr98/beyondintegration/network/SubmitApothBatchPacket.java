package com.solr98.beyondintegration.network;

import com.solr98.beyondintegration.feature.enchant.merge.AffixSetService;
import com.solr98.beyondintegration.feature.enchant.merge.AffixUpgradePlanner;
import com.solr98.beyondintegration.feature.enchant.merge.AffixUpgradeService;
import com.solr98.beyondintegration.feature.enchant.merge.GemSocketService;
import com.solr98.beyondintegration.handler.NetMenuResolver;
import com.wintercogs.beyonddimensions.api.dimensionnet.DimensionsNet;
import com.wintercogs.beyonddimensions.api.dimensionnet.UnifiedStorage;
import com.wintercogs.beyonddimensions.api.storage.key.impl.ItemStackKey;
import com.wintercogs.beyonddimensions.common.menu.BDBaseMenu;
import dev.shadowsoffire.apotheosis.adventure.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.adventure.loot.LootRarity;
import dev.shadowsoffire.apotheosis.adventure.socket.AddSocketsRecipe;
import dev.shadowsoffire.apotheosis.adventure.socket.SocketHelper;
import dev.shadowsoffire.placebo.reload.DynamicHolder;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * C2S：神化模式的「合并」——一次取出装备，依次执行稀有度、词缀强度与宝石镶嵌，最后放回。
 *
 * <p>比逐个发包更安全：多个包各自取出/放回会让后一个包拿不到前一个包写回后的物品。
 * 每一步失败都停止后续步骤（已成功的部分保留），并把物品原样放回网络。
 */
public class SubmitApothBatchPacket {

    /** 表示不改动稀有度。 */
    public static final int RARITY_KEEP = -2;
    /** 表示清除稀有度与词缀。 */
    public static final int RARITY_CLEAR = -1;

    private final ItemStack equipment;
    /** 装备所在的菜单槽位（服务端按槽取物，不从网络里找）。 */
    private final int slotIndex;
    private final int rarityOrdinal;
    private final Map<ResourceLocation, ResourceLocation> picks;
    private final Map<ResourceLocation, Integer> affixes;
    /** 一次合并要镶嵌的宝石（可以多颗，按顺序镶到空槽）。 */
    private final List<ItemStack> gems;
    /** 普通物品赋稀有度时要写入的词缀（计划里随机生成的那份）。 */
    private final List<ResourceLocation> adds;
    /** 普通物品赋稀有度时按规则生成的镶孔数。 */
    private final int sockets;
    /** 服务端下发的掷骰种子（0 = 没有，服务端自己随机）。 */
    private final long seed;
    /** 计划添加的宝石位数量（每次合并按 add_sockets 配方扣材料 +1 孔）。 */
    private final int addSockets;

    public SubmitApothBatchPacket(ItemStack equipment, int rarityOrdinal,
                                  Map<ResourceLocation, ResourceLocation> picks,
                                  Map<ResourceLocation, Integer> affixes,
                                  ItemStack gem) {
        this(equipment, rarityOrdinal, picks, affixes,
                gem == null || gem.isEmpty() ? List.of() : List.of(gem), List.of(), 0, 0L);
    }

    public SubmitApothBatchPacket(ItemStack equipment, int rarityOrdinal,
                                  Map<ResourceLocation, ResourceLocation> picks,
                                  Map<ResourceLocation, Integer> affixes,
                                  ItemStack gem, List<ResourceLocation> adds, int sockets) {
        this(equipment, rarityOrdinal, picks, affixes,
                gem == null || gem.isEmpty() ? List.of() : List.of(gem), adds, sockets, 0L);
    }

    public SubmitApothBatchPacket(ItemStack equipment, int slotIndex, int rarityOrdinal,
                                  Map<ResourceLocation, ResourceLocation> picks,
                                  Map<ResourceLocation, Integer> affixes,
                                  List<ItemStack> gems, List<ResourceLocation> adds,
                                  int sockets, long seed) {
        this(equipment, slotIndex, rarityOrdinal, picks, affixes, gems, adds, sockets, seed, 0);
    }

    public SubmitApothBatchPacket(ItemStack equipment, int slotIndex, int rarityOrdinal,
                                  Map<ResourceLocation, ResourceLocation> picks,
                                  Map<ResourceLocation, Integer> affixes,
                                  List<ItemStack> gems, List<ResourceLocation> adds,
                                  int sockets, long seed, int addSockets) {
        this.equipment = equipment == null ? ItemStack.EMPTY : equipment.copyWithCount(1);
        this.slotIndex = slotIndex;
        this.rarityOrdinal = rarityOrdinal;
        this.picks = picks == null ? Map.of() : Map.copyOf(picks);
        this.affixes = affixes == null ? Map.of() : Map.copyOf(affixes);
        this.gems = gems == null ? List.of() : List.copyOf(gems);
        this.adds = adds == null ? List.of() : List.copyOf(adds);
        this.sockets = sockets;
        this.seed = seed;
        this.addSockets = addSockets;
    }

    public SubmitApothBatchPacket(ItemStack equipment, int rarityOrdinal,
                                  Map<ResourceLocation, ResourceLocation> picks,
                                  Map<ResourceLocation, Integer> affixes,
                                  List<ItemStack> gems, List<ResourceLocation> adds,
                                  int sockets, long seed) {
        this(equipment, -1, rarityOrdinal, picks, affixes, gems, adds, sockets, seed);
    }

    public SubmitApothBatchPacket(ItemStack equipment, int rarityOrdinal,
                                  Map<ResourceLocation, ResourceLocation> picks,
                                  Map<ResourceLocation, Integer> affixes,
                                  ItemStack gem, List<ResourceLocation> adds, int sockets, long seed) {
        this(equipment, rarityOrdinal, picks, affixes,
                gem == null || gem.isEmpty() ? List.of() : List.of(gem), adds, sockets, seed);
    }

    public static void encode(SubmitApothBatchPacket msg, FriendlyByteBuf buf) {
        buf.writeItem(msg.equipment);
        buf.writeVarInt(msg.slotIndex);
        buf.writeVarInt(msg.rarityOrdinal);
        buf.writeVarInt(msg.picks.size());
        for (Map.Entry<ResourceLocation, ResourceLocation> e : msg.picks.entrySet()) {
            buf.writeResourceLocation(e.getKey());
            buf.writeResourceLocation(e.getValue());
        }
        buf.writeVarInt(msg.affixes.size());
        for (Map.Entry<ResourceLocation, Integer> e : msg.affixes.entrySet()) {
            buf.writeResourceLocation(e.getKey());
            buf.writeVarInt(e.getValue());
        }
        buf.writeVarInt(msg.gems.size());
        for (ItemStack gem : msg.gems) {
            buf.writeItem(gem);
        }
        buf.writeVarInt(msg.adds.size());
        for (ResourceLocation id : msg.adds) {
            buf.writeResourceLocation(id);
        }
        buf.writeVarInt(msg.sockets);
        buf.writeLong(msg.seed);
        buf.writeVarInt(msg.addSockets);
    }

    public static SubmitApothBatchPacket decode(FriendlyByteBuf buf) {
        ItemStack stack = buf.readItem();
        int slotIndex = buf.readVarInt();
        int ordinal = buf.readVarInt();
        int pickCount = buf.readVarInt();
        Map<ResourceLocation, ResourceLocation> picks = new HashMap<>();
        for (int i = 0; i < pickCount; i++) {
            picks.put(buf.readResourceLocation(), buf.readResourceLocation());
        }
        int affixCount = buf.readVarInt();
        Map<ResourceLocation, Integer> affixes = new HashMap<>();
        for (int i = 0; i < affixCount; i++) {
            affixes.put(buf.readResourceLocation(), buf.readVarInt());
        }
        int gemCount = buf.readVarInt();
        List<ItemStack> gems = new ArrayList<>();
        for (int i = 0; i < gemCount; i++) {
            gems.add(buf.readItem());
        }
        int addCount = buf.readVarInt();
        List<ResourceLocation> adds = new ArrayList<>();
        for (int i = 0; i < addCount; i++) {
            adds.add(buf.readResourceLocation());
        }
        int sockets = buf.readVarInt();
        long seed = buf.readLong();
        int addSockets = buf.readVarInt();
        return new SubmitApothBatchPacket(stack, slotIndex, ordinal, picks, affixes, gems, adds, sockets, seed, addSockets);
    }

    public static void handle(SubmitApothBatchPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) {
                return;
            }
            DimensionsNet net = NetMenuResolver.resolve(player);
            if (net == null) {
                return;
            }
            // 装备在合并槽里（不在网络）：按槽位取物，处理完写回槽位
            if (!(player.containerMenu instanceof BDBaseMenu base)) {
                return;
            }
            if (msg.slotIndex < 0 || msg.slotIndex >= base.slots.size()) {
                return;
            }
            Slot slot = base.getSlot(msg.slotIndex);
            ItemStack item = slot.getItem();
            if (item.isEmpty()) {
                player.displayClientMessage(
                        Component.translatable("gui.beyond_integration.merge.fail.no_item"), false);
                return;
            }

            UnifiedStorage storage = net.getUnifiedStorage();
            ItemStack working = item.copy();
            RandomSource rng = msg.seed != 0L ? RandomSource.create(msg.seed) : player.getRandom();
            Component message = run(player, net, storage, working, msg, rng);
            slot.set(working);
            slot.setChanged();
            if (message != null) {
                player.displayClientMessage(message, false);
            }
        });
        ctx.get().setPacketHandled(true);
    }

    /** 依次执行三种修改；返回给玩家看的提示（失败时是失败原因）。 */
    private static Component run(ServerPlayer player, DimensionsNet net, UnifiedStorage storage,
                                 ItemStack working, SubmitApothBatchPacket msg, RandomSource rng) {
        Component message = null;

        // 1) 稀有度：保持 / 清除 / 升级或赋稀有度
        if (msg.rarityOrdinal != RARITY_KEEP) {
            if (msg.rarityOrdinal == RARITY_CLEAR) {
                message = AffixUpgradeService.clear(player, storage, working).message();
            } else {
                DynamicHolder<LootRarity> target = AffixUpgradePlanner.byOrdinal(msg.rarityOrdinal);
                if (target == null) {
                    return Component.translatable("gui.beyond_integration.merge.fail.no_rarity");
                }
                AffixUpgradeService.Outcome outcome;
                if (!AffixHelper.getRarity(working).isBound()) {
                    // 普通物品：赋稀有度 + 写入计划词缀（被替换的通过 picks 映射）+ 规则生成的插槽
                    List<ResourceLocation> planned = new ArrayList<>();
                    for (ResourceLocation id : msg.adds) {
                        planned.add(msg.picks.getOrDefault(id, id));
                    }
                    outcome = AffixUpgradeService.assignRarity(
                            net, working, target.get(), planned, msg.sockets, rng);
                } else {
                    outcome = AffixUpgradeService.upgrade(
                            net, working, target.get(), msg.picks, List.of(), rng);
                }
                message = outcome.message();
                if (!outcome.ok()) {
                    return message;
                }
            }
        }

        // 1.5) 添加宝石位：按 add_sockets 配方消耗材料，每个 +1 孔
        for (int i = 0; i < msg.addSockets; i++) {
            Component err = addOneSocket(player, storage, working);
            if (err != null) {
                return err;
            }
            message = Component.translatable("gui.beyond_integration.merge.socket_added",
                    SocketHelper.getSockets(working));
        }

        // 2) 词缀强度
        for (Map.Entry<ResourceLocation, Integer> e : msg.affixes.entrySet()) {
            AffixSetService.Outcome outcome = AffixSetService.setPercent(net, working, e.getKey(), e.getValue());
            message = outcome.message();
            if (!outcome.ok()) {
                return message;
            }
        }

        // 3) 宝石镶嵌：一次可以镶多颗，按顺序填满空槽
        for (ItemStack gem : msg.gems) {
            if (gem.isEmpty()) {
                continue;
            }
            GemSocketService.Outcome outcome = GemSocketService.socket(net, working, gem);
            message = outcome.message();
            if (!outcome.ok()) {
                break;
            }
        }
        return message;
    }

    /** 按 Apotheosis 的 add_sockets 配方给装备 +1 个宝石位；失败返回错误消息，成功返回 null。 */
    private static Component addOneSocket(ServerPlayer player, UnifiedStorage storage, ItemStack working) {
        int sockets = SocketHelper.getSockets(working);
        AddSocketsRecipe recipe = null;
        for (Recipe<?> r : player.level().getRecipeManager().getAllRecipesFor(RecipeType.SMITHING)) {
            if (r instanceof AddSocketsRecipe add && sockets < add.getMaxSockets()) {
                recipe = add;
                break;
            }
        }
        if (recipe == null) {
            return Component.translatable("gui.beyond_integration.merge.fail.no_socket_room");
        }
        ItemStack material = null;
        for (ItemStack candidate : recipe.getInput().getItems()) {
            if (!candidate.isEmpty()) {
                material = candidate.copyWithCount(1);
                break;
            }
        }
        if (material == null) {
            return Component.translatable("gui.beyond_integration.merge.fail.no_socket_material");
        }
        ItemStackKey key = new ItemStackKey(material);
        if (storage.extract(key, 1, true, false).amount() < 1) {
            return Component.translatable("gui.beyond_integration.merge.fail.materials");
        }
        if (storage.extract(key, 1, false, false).amount() < 1) {
            return Component.translatable("gui.beyond_integration.merge.fail.materials");
        }
        SocketHelper.setSockets(working, sockets + 1);
        return null;
    }
}
