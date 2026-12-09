package com.thenathe.vanillaplus.client.mixin;

import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AdvancementWidget.class)
public interface AdvancementWidgetAccessor {
    @Accessor("progress")
    AdvancementProgress vanillaPlus$progress();

    @Accessor("x")
    int vanillaPlus$x();

    @Accessor("y")
    int vanillaPlus$y();

    /** The width of the title box drawn when the advancement is hovered. */
    @Accessor("width")
    int vanillaPlus$boxWidth();
}
