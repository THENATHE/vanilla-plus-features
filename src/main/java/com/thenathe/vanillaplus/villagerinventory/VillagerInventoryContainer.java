package com.thenathe.vanillaplus.villagerinventory;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Nine slots: the villager's own eight, passed straight through to its inventory, and the breeding-food readout.
 * Nothing here holds items of its own, so closing the screen, a second viewer or the villager going away can
 * never copy or strand an item.
 */
final class VillagerInventoryContainer implements Container {
    static final int SIZE = 9;
    static final int INFO_SLOT = SIZE - 1;

    private final AbstractVillager villager;
    private final SimpleContainer items;
    private final VillagerInfo info;

    VillagerInventoryContainer(AbstractVillager villager) {
        this.villager = villager;
        this.items = villager.getInventory();
        this.info = new VillagerInfo(villager);
    }

    /** The villager slots shown; vanilla villagers have exactly eight. */
    private boolean isVillagerSlot(int slot) {
        return slot >= 0 && slot < Math.min(INFO_SLOT, items.getContainerSize());
    }

    @Override
    public int getContainerSize() {
        return SIZE;
    }

    @Override
    public boolean isEmpty() {
        return items.isEmpty();
    }

    @Override
    public ItemStack getItem(int slot) {
        if (slot == INFO_SLOT) {
            return info.item();
        }
        return isVillagerSlot(slot) ? items.getItem(slot) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItem(int slot, int count) {
        return isVillagerSlot(slot) ? items.removeItem(slot, count) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return isVillagerSlot(slot) ? items.removeItemNoUpdate(slot) : ItemStack.EMPTY;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (isVillagerSlot(slot)) {
            items.setItem(slot, stack);
        }
    }

    @Override
    public int getMaxStackSize() {
        return items.getMaxStackSize();
    }

    @Override
    public void setChanged() {
        items.setChanged();
    }

    @Override
    public boolean stillValid(Player player) {
        return player instanceof ServerPlayer serverPlayer && VillagerInventories.stillValid(serverPlayer, villager);
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return isVillagerSlot(slot) && VillagerInventoryMenu.accepts(villager, stack);
    }

    @Override
    public void clearContent() {
        // The villager's items are never cleared through its screen.
    }
}
