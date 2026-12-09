package com.thenathe.vanillaplus.hoppers;

import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * A hopper screen slot that knows the module rules: modules only in their own slot, one module per slot and one
 * filter item. The same slot runs on the server and, with the mod, on the client, where it predicts the server's
 * answer so nothing flickers. A client without the mod predicts vanilla's answer; the server then refuses the click
 * and sends the slot and cursor back, which is all the protocol allows.
 */
public final class ModuleSlot extends Slot {
    private final boolean clientSide;

    public ModuleSlot(Container hopper, int slot, int x, int y, Section section, boolean clientSide) {
        super(hopper, slot, x, y, section);
        this.clientSide = clientSide;
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return !HopperModules.rulesActive(clientSide) || HopperModules.playerMayPlace(getContainerSlot(), stack);
    }

    @Override
    public int getMaxStackSize(ItemStack stack) {
        int vanillaMax = super.getMaxStackSize(stack);
        if (!HopperModules.rulesActive(clientSide)) {
            return vanillaMax;
        }
        return HopperModules.playerMaxStack(container, getContainerSlot(), stack, vanillaMax);
    }
}
