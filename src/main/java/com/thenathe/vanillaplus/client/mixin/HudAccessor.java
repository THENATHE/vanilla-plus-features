package com.thenathe.vanillaplus.client.mixin;

import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Hud.class)
public interface HudAccessor {
    /** The health the hearts show, which trails the real value for a moment after damage. */
    @Accessor("displayHealth")
    int vanillaPlus$displayHealth();
}
