package com.thenathe.vanillaplus.client.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AbstractContainerScreen.class)
public interface AbstractContainerScreenAccessor {
    @Accessor("leftPos")
    int vanillaPlus$leftPos();

    @Accessor("topPos")
    int vanillaPlus$topPos();

    @Accessor("imageWidth")
    int vanillaPlus$imageWidth();

    @Accessor("imageHeight")
    int vanillaPlus$imageHeight();

    /** Only for screens that change their own width before laying themselves out. */
    @Mutable
    @Accessor("imageWidth")
    void vanillaPlus$setImageWidth(int width);
}
