package com.thenathe.vanillaplus.client.mixin;

import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AdvancementTab.class)
public interface AdvancementTabAccessor {
    @Accessor("hovered")
    AdvancementWidget vanillaPlus$hovered();

    @Accessor("scrollX")
    double vanillaPlus$scrollX();

    @Accessor("scrollY")
    double vanillaPlus$scrollY();
}
