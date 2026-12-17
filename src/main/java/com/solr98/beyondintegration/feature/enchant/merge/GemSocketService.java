package com.solr98.beyondintegration.feature.enchant.merge;

import com.wintercogs.beyonddimensions.api.dimensionnet.DimensionsNet;
import com.wintercogs.beyonddimensions.api.dimensionnet.UnifiedStorage;
import com.wintercogs.beyonddimensions.api.storage.key.impl.ItemStackKey;
import dev.shadowsoffire.apotheosis.adventure.loot.LootCategory;
import dev.shadowsoffire.apotheosis.adventure.socket.SocketHelper;
import dev.shadowsoffire.apotheosis.adventure.socket.SocketedGems;
import dev.shadowsoffire.apotheosis.adventure.socket.gem.GemInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * 神化「镶嵌宝石」：把网络里的一颗宝石嵌入装备的下一个空插槽。
 *
 * <p>与 Apotheosis 镶嵌一致：用 {@link GemInstance#socketed} 生成实例，
 * 再 {@code SocketHelper.setGems} 写回；宝石从网络扣除。
 */
public final class GemSocketService {

    public record Outcome(boolean ok, Component message, int used, int sockets) {
    }

    private GemSocketService() {
    }

    public static Outcome socket(DimensionsNet net, ItemStack stack, ItemStack gem) {
        if (net == null || stack == null || stack.isEmpty()) {
            return fail("gui.beyond_integration.merge.fail.no_item");
        }
        if (gem == null || gem.isEmpty()) {
            return fail("gui.beyond_integration.merge.fail.no_gem");
        }
        int sockets = SocketHelper.getSockets(stack);
        if (sockets <= 0) {
            return fail("gui.beyond_integration.merge.fail.no_sockets");
        }
        SocketedGems current = SocketHelper.getGems(stack);
        int used = 0;
        for (int i = 0; i < current.size(); i++) {
            GemInstance inst = current.get(i);
            if (inst != null && inst.isValid()) {
                used++;
            }
        }
        if (used >= sockets) {
            return fail("gui.beyond_integration.merge.fail.sockets_full");
        }
        LootCategory category = LootCategory.forItem(stack);
        if (category.isNone()) {
            return fail("gui.beyond_integration.merge.fail.no_gem");
        }
        // 宝石必须适用于该装备类别（例如弓宝石不能镶到剑上）
        if (!GemInstance.socketed(category, gem.copyWithCount(1)).isValid()) {
            return fail("gui.beyond_integration.merge.fail.gem_incompatible");
        }
        UnifiedStorage storage = net.getUnifiedStorage();
        ItemStackKey gemKey = new ItemStackKey(gem.copyWithCount(1));
        if (storage.extract(gemKey, 1, true, false).amount() < 1) {
            return fail("gui.beyond_integration.merge.fail.materials");
        }
        if (storage.extract(gemKey, 1, false, false).amount() < 1) {
            return fail("gui.beyond_integration.merge.fail.materials");
        }
        List<GemInstance> gems = new ArrayList<>();
        for (int i = 0; i < current.size(); i++) {
            gems.add(current.get(i));
        }
        gems.add(GemInstance.socketed(category, gem.copyWithCount(1)));
        SocketHelper.setGems(stack, new SocketedGems(gems));
        return new Outcome(true,
                Component.translatable("gui.beyond_integration.merge.gem_socketed", gem.getHoverName()),
                used + 1, sockets);
    }

    private static Outcome fail(String key) {
        return new Outcome(false, Component.translatable(key), 0, 0);
    }
}
