package com.thenathe.vanillaplus.client.mixin;

import com.thenathe.vanillaplus.client.portable.OpenItemMarks;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Greys out the box or ender chest whose screen is open, over the item and under the hover highlight. */
@Mixin(SlotWidget.class)
abstract class SlotWidgetMixin extends AbstractWidget {
    @Shadow
    @Final
    private Slot slot;

    private SlotWidgetMixin(int x, int y, int width, int height, Component message) {
        super(x, y, width, height, message);
    }

    @Inject(method = "extractWidgetRenderState", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/inventory/SlotWidget;extractSlotHighlight(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/resources/Identifier;)V",
            ordinal = 2))
    private void vanillaPlus$greyOpenItem(GuiGraphicsExtractor graphics, CallbackInfo callback) {
        if (OpenItemMarks.isGreyed(slot)) {
            int x = getX() + 1;
            int y = getY() + 1;
            graphics.fill(x, y, x + 16, y + 16, OpenItemMarks.overlayColour());
        }
    }
}
