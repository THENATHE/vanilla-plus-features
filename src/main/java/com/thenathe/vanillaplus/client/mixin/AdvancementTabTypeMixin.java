package com.thenathe.vanillaplus.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.thenathe.vanillaplus.client.advancements.RoomyAdvancements;
import net.minecraft.client.gui.screens.advancements.AdvancementTabType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Tabs on the right and below follow the window's edges. */
@Mixin(AdvancementTabType.class)
abstract class AdvancementTabTypeMixin {
    @ModifyExpressionValue(method = "getX", at = @At(value = "CONSTANT", args = "intValue=248"))
    private int vanillaPlus$rightTabX(int vanillaX) {
        return RoomyAdvancements.rightTabX();
    }

    @ModifyExpressionValue(method = "getY", at = @At(value = "CONSTANT", args = "intValue=136"))
    private int vanillaPlus$lowerTabY(int vanillaY) {
        return RoomyAdvancements.lowerTabY();
    }
}
