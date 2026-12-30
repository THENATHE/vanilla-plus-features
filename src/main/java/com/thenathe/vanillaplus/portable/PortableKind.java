package com.thenathe.vanillaplus.portable;

import com.thenathe.vanillaplus.config.ServerConfig;
import net.minecraft.world.item.ItemStack;

/**
 * What opens from an item. The first two are the wheel protocol's kinds and their ordinals its kind bytes; crafting
 * stations aren't part of that protocol.
 */
public enum PortableKind {
    SHULKER_BOX,
    ENDER_CHEST,
    CRAFTING_STATION;

    public static PortableKind byId(int id) {
        return id == 0 ? SHULKER_BOX : id == 1 ? ENDER_CHEST : null;
    }

    public static PortableKind of(ItemStack stack) {
        if (PortableItems.isShulkerBox(stack) && stack.getCount() == 1) {
            return SHULKER_BOX;
        }
        if (PortableItems.isEnderChest(stack)) {
            return ENDER_CHEST;
        }
        return CraftingStation.of(stack) != null ? CRAFTING_STATION : null;
    }

    public int id() {
        return ordinal();
    }

    public boolean enabled() {
        ServerConfig config = ServerConfig.get();
        return switch (this) {
            case SHULKER_BOX -> config.openShulkerBoxes;
            case ENDER_CHEST -> config.openEnderChests;
            case CRAFTING_STATION -> config.openStations;
        };
    }
}
