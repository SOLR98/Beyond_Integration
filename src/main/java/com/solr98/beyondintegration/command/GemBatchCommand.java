package com.solr98.beyondintegration.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.solr98.beyondintegration.handler.NetMenuResolver;
import com.wintercogs.beyonddimensions.api.dimensionnet.DimensionsNet;
import com.wintercogs.beyonddimensions.api.dimensionnet.UnifiedStorage;
import com.wintercogs.beyonddimensions.api.storage.key.impl.ItemStackKey;
import dev.shadowsoffire.apotheosis.adventure.Adventure;
import dev.shadowsoffire.apotheosis.adventure.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.adventure.loot.LootRarity;
import dev.shadowsoffire.apotheosis.adventure.loot.RarityRegistry;
import dev.shadowsoffire.apotheosis.adventure.socket.gem.Gem;
import dev.shadowsoffire.apotheosis.adventure.socket.gem.GemItem;
import dev.shadowsoffire.apotheosis.adventure.socket.gem.GemRegistry;
import dev.shadowsoffire.placebo.reload.DynamicHolder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * {@code /bdtools gems <稀有度> [数量]}：批量生成指定稀有度的宝石并直接输入网络（默认 1，最多 256）。
 *
 * <p>宝石类型在「该稀有度合法」的池子里随机；生成方式与创造模式标签页一致
 * （{@code setGem} + {@code setRarity}）。
 */
public final class GemBatchCommand {

    private GemBatchCommand() {
    }

    public static LiteralArgumentBuilder<CommandSourceStack> register() {
        return Commands.literal("gems")
                .then(Commands.argument("rarity", StringArgumentType.word())
                        .suggests((ctx, builder) -> {
                            List<String> ids = new ArrayList<>();
                            for (var key : RarityRegistry.INSTANCE.getKeys()) {
                                ids.add(key.toString());
                            }
                            return SharedSuggestionProvider.suggest(ids, builder);
                        })
                        .executes(ctx -> run(ctx.getSource(),
                                StringArgumentType.getString(ctx, "rarity"), 1))
                        .then(Commands.argument("count", IntegerArgumentType.integer(1, 256))
                                .executes(ctx -> run(ctx.getSource(),
                                        StringArgumentType.getString(ctx, "rarity"),
                                        IntegerArgumentType.getInteger(ctx, "count")))));
    }

    private static int run(CommandSourceStack source, String rarityId, int count) {
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            return 0;
        }
        DynamicHolder<LootRarity> rarityHolder = RarityRegistry.byLegacyId(rarityId);
        if (rarityHolder == null || !rarityHolder.isBound()) {
            source.sendFailure(Component.translatable("gui.beyond_integration.merge.fail.no_rarity"));
            return 0;
        }
        LootRarity rarity = rarityHolder.get();
        List<Gem> pool = new ArrayList<>();
        for (Gem gem : GemRegistry.INSTANCE.getValues()) {
            if (gem.clamp(rarity) == rarity) {
                pool.add(gem);
            }
        }
        if (pool.isEmpty()) {
            source.sendFailure(Component.translatable("gui.beyond_integration.merge.fail.no_rarity"));
            return 0;
        }
        DimensionsNet net = NetMenuResolver.resolve(player);
        if (net == null) {
            net = DimensionsNet.getPrimaryNetFromPlayer(player);
        }
        if (net == null) {
            source.sendFailure(Component.translatable("gui.beyond_integration.merge.fail.materials"));
            return 0;
        }
        UnifiedStorage storage = net.getUnifiedStorage();
        RandomSource random = player.getRandom();
        int inserted = 0;
        for (int i = 0; i < count; i++) {
            Gem gem = pool.get(random.nextInt(pool.size()));
            ItemStack stack = new ItemStack(Adventure.Items.GEM.get());
            GemItem.setGem(stack, gem);
            AffixHelper.setRarity(stack, rarity);
            if (storage.insert(new ItemStackKey(stack), 1, false).isEmpty()) {
                inserted++;
            }
        }
        final int ok = inserted;
        source.sendSuccess(() -> Component.translatable("gui.beyond_integration.merge.gems_given",
                ok, rarityId), false);
        return inserted;
    }
}
