package com.solr98.beyondintegration.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.solr98.beyondintegration.feature.enchant.merge.AffixUpgradePreview;
import com.solr98.beyondintegration.feature.enchant.merge.AffixUpgradeService;
import com.solr98.beyondintegration.handler.NetMenuResolver;
import com.wintercogs.beyonddimensions.api.dimensionnet.DimensionsNet;
import dev.shadowsoffire.apotheosis.adventure.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.adventure.loot.LootRarity;
import dev.shadowsoffire.apotheosis.adventure.loot.RarityRegistry;
import dev.shadowsoffire.placebo.reload.DynamicHolder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * {@code /bdtools rarityupgrade <稀有度> [confirm]}：把主手物品的神化稀有度提升一档（测试/管理用）。
 *
 * <p>不带 {@code confirm} 只打印预览（会失效的词缀 + 费用）；带 {@code confirm} 才真正执行。
 * 材料从当前打开的网络菜单（回退主网络）里扣。
 */
public final class RarityUpgradeCommand {

    private RarityUpgradeCommand() {
    }

    public static LiteralArgumentBuilder<CommandSourceStack> register() {
        return Commands.literal("rarityupgrade")
                .then(Commands.argument("rarity", StringArgumentType.word())
                        .suggests((ctx, builder) -> {
                            List<String> ids = new ArrayList<>();
                            for (var key : RarityRegistry.INSTANCE.getKeys()) {
                                ids.add(key.toString());
                            }
                            return SharedSuggestionProvider.suggest(ids, builder);
                        })
                        .executes(ctx -> run(ctx.getSource(), StringArgumentType.getString(ctx, "rarity"), false))
                        .then(Commands.literal("confirm")
                                .executes(ctx -> run(ctx.getSource(), StringArgumentType.getString(ctx, "rarity"), true))));
    }

    private static int run(CommandSourceStack source, String rarityId, boolean confirm) {
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            source.sendFailure(Component.translatable("gui.beyond_integration.merge.fail.no_item"));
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
        DynamicHolder<LootRarity> target = RarityRegistry.byLegacyId(rarityId);
        if (target == null || !target.isBound()) {
            source.sendFailure(Component.translatable("gui.beyond_integration.merge.fail.no_rarity"));
            return 0;
        }
        ItemStack stack = player.getMainHandItem();
        if (stack.isEmpty() || !AffixHelper.hasAffixes(stack)) {
            source.sendFailure(Component.translatable("gui.beyond_integration.merge.fail.not_affixed"));
            return 0;
        }
        if (!confirm) {
            AffixUpgradePreview preview = AffixUpgradePreview.of(stack, target.get());
            source.sendSuccess(() -> Component.literal("目标稀有度: " + rarityId), false);
            for (Component line : preview.messages()) {
                source.sendSuccess(() -> line, false);
            }
            source.sendSuccess(() -> Component.literal("输入 /bdtools rarityupgrade " + rarityId + " confirm 执行"), false);
            return 1;
        }
        AffixUpgradeService.Outcome outcome = AffixUpgradeService.upgrade(
                net, stack, target.get(), java.util.Map.of(), java.util.List.of(), player.getRandom());
        if (outcome.ok()) {
            player.getInventory().setChanged();
            player.containerMenu.broadcastChanges();
            source.sendSuccess(() -> outcome.message(), false);
            return 1;
        }
        player.displayClientMessage(outcome.message(), false);
        return 0;
    }
}
