package com.thenathe.vanillaplus.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.thenathe.vanillaplus.client.advancements.RoomyAdvancements;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A description box flips above its advancement when it would run past the bottom of the window's inside. */
@Mixin(AdvancementWidget.class)
abstract class AdvancementWidgetMixin {
    @ModifyExpressionValue(method = "extractHover", at = @At(value = "CONSTANT", args = "intValue=113"))
    private int vanillaPlus$insideHeight(int vanillaHeight) {
        return RoomyAdvancements.insideHeight();
    }
}
