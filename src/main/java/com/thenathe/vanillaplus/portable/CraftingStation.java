package com.thenathe.vanillaplus.portable;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The blocks whose screen opens from the item. Only stations that work the same without a block belong here: an anvil
 * wears down with use, which an item can't, and an enchanting table's strength comes from the bookshelves around it.
 */
enum CraftingStation {
    CRAFTING_TABLE(Items.CRAFTING_TABLE, "container.crafting", Stats.INTERACT_WITH_CRAFTING_TABLE, StationMenus.Crafting::new),
    STONECUTTER(Items.STONECUTTER, "container.stonecutter", Stats.INTERACT_WITH_STONECUTTER, StationMenus.Stonecutting::new),
    SMITHING_TABLE(Items.SMITHING_TABLE, "container.upgrade", Stats.INTERACT_WITH_SMITHING_TABLE, StationMenus.Smithing::new),
    LOOM(Items.LOOM, "container.loom", Stats.INTERACT_WITH_LOOM, StationMenus.Weaving::new),
    CARTOGRAPHY_TABLE(Items.CARTOGRAPHY_TABLE, "container.cartography_table", Stats.INTERACT_WITH_CARTOGRAPHY_TABLE,
            StationMenus.Cartography::new),
    GRINDSTONE(Items.GRINDSTONE, "container.grindstone_title", Stats.INTERACT_WITH_GRINDSTONE, StationMenus.Grinding::new);

    private final Item item;
    private final Component title;
    private final Identifier statistic;
    private final MenuFactory menuFactory;

    private interface MenuFactory {
        AbstractContainerMenu create(int containerId, Inventory inventory, PortableSession session);
    }

    CraftingStation(Item item, String titleKey, Identifier statistic, MenuFactory menuFactory) {
        this.item = item;
        this.title = Component.translatable(titleKey);
        this.statistic = statistic;
        this.menuFactory = menuFactory;
    }

    /** The station {@code stack} is, whatever its count, or null. */
    static CraftingStation of(ItemStack stack) {
        for (CraftingStation station : values()) {
            if (stack.is(station.item)) {
                return station;
            }
        }
        return null;
    }

    Component title() {
        return title;
    }

    Identifier statistic() {
        return statistic;
    }

    AbstractContainerMenu createMenu(int containerId, Inventory inventory, PortableSession session) {
        return menuFactory.create(containerId, inventory, session);
    }
}
