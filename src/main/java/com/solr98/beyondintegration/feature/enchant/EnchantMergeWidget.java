package com.solr98.beyondintegration.feature.enchant;

import com.mojang.datafixers.util.Pair;
import com.wintercogs.beyonddimensions.api.menu.widget.ClearableWidget;
import com.wintercogs.beyonddimensions.api.menu.widget.MenuWidget;
import com.wintercogs.beyonddimensions.api.menu.workbench.PlayerWorkbenches;
import com.wintercogs.beyonddimensions.api.storage.handler.IStackHandler;
import com.wintercogs.beyonddimensions.common.menu.BDBaseMenu;
import com.wintercogs.beyonddimensions.common.menu.widget.CraftingWidget;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

/**
 * 存储界面里的「附魔合并」单槽部件：给右侧扩展面板提供一个真实的装备槽，玩家可把装备放进来。
 * <p>面板通过 {@link #inputSlot()} 拿到槽位下标，用 BdSlot 画出来并作为合并目标提交；
 * 界面关闭时按 BD 的工作台规则把槽里的物品退回网络或背包。
 * <p>玩家盔甲(36..39)/副手(40)槽并入工作台区域，保留空槽提示图标。
 */
public class EnchantMergeWidget extends MenuWidget implements ClearableWidget {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("beyond_integration", "enchant_merge");

    private final IStackHandler storage;

    /** 盔甲槽的空槽提示纹理（36=靴 … 39=头盔），顺序与 Inventory 索引一致。 */
    private static final ResourceLocation[] ARMOR_SLOT_ICONS = {
            InventoryMenu.EMPTY_ARMOR_SLOT_BOOTS,
            InventoryMenu.EMPTY_ARMOR_SLOT_LEGGINGS,
            InventoryMenu.EMPTY_ARMOR_SLOT_CHESTPLATE,
            InventoryMenu.EMPTY_ARMOR_SLOT_HELMET,
    };

    public EnchantMergeWidget(BDBaseMenu menu, IStackHandler storage) {
        super(menu);
        this.storage = storage;
        addSlot(new Slot(new SimpleContainer(1), 0, 0, 0));
        // 玩家装备（盔甲 36..39）与副手（40）：工作台区域显示，可直接拖入合并槽
        for (int i = 0; i < 4; i++) {
            final ResourceLocation emptyIcon = ARMOR_SLOT_ICONS[i];
            addSlot(new Slot(menu.player.getInventory(), 36 + i, 0, 0) {
                @Override
                public Pair<ResourceLocation, ResourceLocation> getNoItemIcon() {
                    return Pair.of(InventoryMenu.BLOCK_ATLAS, emptyIcon);
                }
            });
        }
        addSlot(new Slot(menu.player.getInventory(), 40, 0, 0) {
            @Override
            public Pair<ResourceLocation, ResourceLocation> getNoItemIcon() {
                return Pair.of(InventoryMenu.BLOCK_ATLAS, InventoryMenu.EMPTY_ARMOR_SLOT_SHIELD);
            }
        });
    }

    /** 装备槽在菜单 {@code slots} 里的下标。 */
    public int inputSlot() {
        return start();
    }

    /** 第 {@code i} 个盔甲槽（0=靴 … 3=头盔）在菜单里的下标。 */
    public int armorSlot(int i) {
        return start() + 1 + i;
    }

    /** 副手槽在菜单里的下标。 */
    public int offhandSlot() {
        return start() + 5;
    }

    @Override
    public void clearItems(boolean toStorageFirst) {
        if (!(menu.player instanceof ServerPlayer)) return;
        Slot slot = menu.slots.get(inputSlot());
        ItemStack stack = slot.getItem();
        if (stack.isEmpty()) return;
        slot.set(ItemStack.EMPTY);
        CraftingWidget.returnStack(menu.player, storage, stack.copy(), toStorageFirst);
    }

    @Override
    public void removed(@NotNull Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) return;
        PlayerWorkbenches workbenches = PlayerWorkbenches.of(player);
        if (!workbenches.keep() && !serverPlayer.hasDisconnected()) {
            clearItems(workbenches.returnToStorage());
        }
    }
}
