package com.thenathe.vanillaplus.portable;

import com.thenathe.vanillaplus.config.ServerConfig;
import net.minecraft.world.item.ItemStack;

/** What an open request targets; the ordinal values are the protocol's kind bytes. */
public enum PortableKind {
    SHULKER_BOX,
    ENDER_CHEST;

    public static PortableKind byId(int id) {
        return id == 0 ? SHULKER_BOX : id == 1 ? ENDER_CHEST : null;
    }

    public static PortableKind of(ItemStack stack) {
        if (PortableItems.isShulkerBox(stack) && stack.getCount() == 1) {
            return SHULKER_BOX;
        }
        return PortableItems.isEnderChest(stack) ? ENDER_CHEST : null;
    }

    public int id() {
        return ordinal();
    }

    public boolean enabled() {
        return this == SHULKER_BOX ? ServerConfig.get().openShulkerBoxes : ServerConfig.get().openEnderChests;
    }
}
