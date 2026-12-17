package com.solr98.beyondintegration.feature.enchant.merge;

import com.wintercogs.beyonddimensions.api.dimensionnet.DimensionsNet;
import com.wintercogs.beyonddimensions.api.dimensionnet.UnifiedStorage;
import com.wintercogs.beyonddimensions.api.storage.key.KeyAmount;
import com.wintercogs.beyonddimensions.api.storage.key.impl.ItemStackKey;
import io.redspace.ironsspellbooks.capabilities.magic.UpgradeData;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.config.ServerConfigs;
import io.redspace.ironsspellbooks.item.armor.UpgradeType;
import io.redspace.ironsspellbooks.util.UpgradeUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;
import java.util.function.Supplier;

/**
 * 铁魔法「属性词条」升级执行器：装 {@code UpgradeType} 的升级宝珠从网络扣除，
 * 然后按官方路径 {@link UpgradeData#addUpgrade} 写回（与奥术铁砧一致）。
 */
public final class IronsUpgradeService {

    public record Outcome(boolean ok, Component message, int total) {
    }

    private IronsUpgradeService() {
    }

    /**
     * 升一次铁魔法词条。
     *
     * @param typeId 升级类型 id，例如 {@code irons_spellbooks:fire_power}
     */
    public static Outcome upgrade(DimensionsNet net, ItemStack stack, ResourceLocation typeId) {
        if (net == null || stack == null || stack.isEmpty()) {
            return fail("gui.beyond_integration.merge.fail.no_item");
        }
        if (!Utils.canBeUpgraded(stack)) {
            return fail("gui.beyond_integration.merge.fail.not_upgradable");
        }
        UpgradeData data = UpgradeData.getUpgradeData(stack);
        if (data.getCount() >= ServerConfigs.MAX_UPGRADES.get()) {
            return fail("gui.beyond_integration.merge.fail.irons_max");
        }
        UpgradeType type = UpgradeType.getUpgrade(typeId).orElse(null);
        if (type == null) {
            return fail("gui.beyond_integration.merge.fail.no_irons_type");
        }
        Optional<Supplier<Item>> container = type.getContainerItem();
        if (container.isEmpty()) {
            return fail("gui.beyond_integration.merge.fail.no_irons_type");
        }
        Item orb = container.get().get();
        UnifiedStorage storage = net.getUnifiedStorage();
        ItemStackKey orbKey = new ItemStackKey(new ItemStack(orb));
        KeyAmount got = storage.extract(orbKey, 1, true, false);
        if (got.amount() < 1) {
            return fail("gui.beyond_integration.merge.fail.materials");
        }
        if (storage.extract(orbKey, 1, false, false).amount() < 1) {
            return fail("gui.beyond_integration.merge.fail.materials");
        }
        String slot = UpgradeUtils.getRelevantEquipmentSlot(stack);
        UpgradeData.getUpgradeData(stack).addUpgrade(stack, type, slot);
        int total = UpgradeData.getUpgradeData(stack).getCount();
        return new Outcome(true,
                Component.translatable("gui.beyond_integration.merge.irons_upgraded", typeId.toString(), total),
                total);
    }

    private static Outcome fail(String key) {
        return new Outcome(false, Component.translatable(key), 0);
    }
}
