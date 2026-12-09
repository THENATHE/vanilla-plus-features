package com.thenathe.vanillaplus.mixin.chalk;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.Display;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The synced data slots of item displays, for building their packets by hand. */
@Mixin(Display.ItemDisplay.class)
public interface ItemDisplayAccessor {
    @Accessor("DATA_ITEM_STACK_ID")
    static EntityDataAccessor<ItemStack> vanillaChalk$itemStack() {
        throw new AssertionError();
    }

    @Accessor("DATA_ITEM_DISPLAY_ID")
    static EntityDataAccessor<Byte> vanillaChalk$itemDisplay() {
        throw new AssertionError();
    }
}
