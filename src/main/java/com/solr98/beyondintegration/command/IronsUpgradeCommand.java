package com.solr98.beyondintegration.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.solr98.beyondintegration.feature.enchant.merge.IronsUpgradeService;
import com.solr98.beyondintegration.handler.NetMenuResolver;
import com.wintercogs.beyonddimensions.api.dimensionnet.DimensionsNet;
import io.redspace.ironsspellbooks.item.armor.UpgradeType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

/** {@code /bdtools ironsupgrade <type>}：给主手可升级装备升一次铁魔法词条（消耗网络里的对应宝珠）。 */
public final class IronsUpgradeCommand {

    private IronsUpgradeCommand() {
    }

    public static LiteralArgumentBuilder<CommandSourceStack> register() {
        return Commands.literal("ironsupgrade")
                .then(Commands.argument("type", StringArgumentType.word())
                        .suggests((ctx, builder) -> {
                            List<String> ids = new ArrayList<>();
                            for (ResourceLocation id : UpgradeType.UPGRADE_REGISTRY.keySet()) {
                                ids.add(id.toString());
                            }
                            return SharedSuggestionProvider.suggest(ids, builder);
                        })
                        .executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayer();
                            if (player == null) {
                                return 0;
                            }
                            DimensionsNet net = NetMenuResolver.resolve(player);
                            if (net == null) {
                                net = DimensionsNet.getPrimaryNetFromPlayer(player);
                            }
                            if (net == null) {
                                ctx.getSource().sendFailure(
                                        Component.translatable("gui.beyond_integration.merge.fail.materials"));
                                return 0;
                            }
                            ResourceLocation typeId = ResourceLocation.tryParse(
                                    StringArgumentType.getString(ctx, "type"));
                            if (typeId == null) {
                                ctx.getSource().sendFailure(
                                        Component.translatable("gui.beyond_integration.merge.fail.no_irons_type"));
                                return 0;
                            }
                            IronsUpgradeService.Outcome outcome =
                                    IronsUpgradeService.upgrade(net, player.getMainHandItem(), typeId);
                            if (outcome.ok()) {
                                player.getInventory().setChanged();
                                player.containerMenu.broadcastChanges();
                            }
                            ctx.getSource().sendSuccess(outcome::message, false);
                            return outcome.ok() ? 1 : 0;
                        }));
    }
}
