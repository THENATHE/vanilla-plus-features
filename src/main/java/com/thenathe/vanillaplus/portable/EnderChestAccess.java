package com.thenathe.vanillaplus.portable;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;

/** Ender chest contents are only reachable while the player carries an ender chest item of their own. */
public final class EnderChestAccess {
    public static final int OFFHAND_INDEX = Inventory.SLOT_OFFHAND;
    private static final int MAIN_INVENTORY_SIZE = 36;

    private EnderChestAccess() {
    }

    /** True when an ender chest item is in the inventory or offhand, directly or in a carried bundle or box. */
    public static boolean carriesEnderChest(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        for (int index = 0; index < MAIN_INVENTORY_SIZE; index++) {
            if (containsEnderChest(inventory.getItem(index), ContainerPath.MAX_STEPS - 1)) {
                return true;
            }
        }
        return containsEnderChest(inventory.getItem(OFFHAND_INDEX), ContainerPath.MAX_STEPS - 1);
    }

    private static boolean containsEnderChest(ItemStack stack, int depthLeft) {
        if (stack.isEmpty()) {
            return false;
        }
        if (PortableItems.isEnderChest(stack)) {
            return true;
        }
        if (depthLeft <= 0) {
            return false;
        }
        BundleContents bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
        if (bundle != null && bundle.itemCopies().anyMatch(inner -> containsEnderChest(inner, depthLeft - 1))) {
            return true;
        }
        if (PortableItems.isShulkerBox(stack)) {
            ItemContainerContents contents = stack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
            return contents.nonEmptyItemCopyStream().anyMatch(inner -> containsEnderChest(inner, depthLeft - 1));
        }
        return false;
    }
}
