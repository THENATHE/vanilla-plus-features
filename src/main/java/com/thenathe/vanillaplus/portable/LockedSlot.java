package com.thenathe.vanillaplus.portable;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Stands in for the slot that holds the opened item (or the item around it) while its screen is open. Nothing can
 * be taken from it or put into it, including stacking extra ender chests onto it with a shift-click.
 */
final class LockedSlot extends Slot {
    LockedSlot(Slot original) {
        super(original.container, original.getContainerSlot(), original.x, original.y, original.getSection());
        this.index = original.index;
    }

    @Override
    public boolean mayPickup(Player player) {
        return false;
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return false;
    }

    @Override
    public boolean allowModification(Player player) {
        return false;
    }

    @Override
    public int getMaxStackSize() {
        return Math.max(1, getItem().getCount());
    }

    @Override
    public int getMaxStackSize(ItemStack stack) {
        return Math.max(1, getItem().getCount());
    }
}
