package com.thenathe.vanillaplus.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.thenathe.vanillaplus.client.advancements.AdvancementParts;
import com.thenathe.vanillaplus.client.advancements.RoomyAdvancements;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The roomier advancements window, and the list of an advancement's parts while it is hovered. */
@Mixin(AdvancementsScreen.class)
abstract class AdvancementsScreenMixin extends Screen {
    /** Where the inside of the window starts within the frame. */
    private static final int INSIDE_X = 9;
    private static final int INSIDE_Y = 18;

    @Shadow
    @Final
    private HeaderAndFooterLayout layout;

    @Shadow
    private int leftPos;

    @Shadow
    private int topPos;

    @Shadow
    private AdvancementTab selectedTab;

    private AdvancementsScreenMixin(Component title) {
        super(title);
    }

    // init() builds the tabs before it lays the screen out, so the size is set before both.
    @Inject(method = {"init", "repositionElements"}, at = @At("HEAD"))
    private void vanillaPlus$fitWindow(CallbackInfo callback) {
        RoomyAdvancements.fit(width, height, layout.getHeaderHeight(), layout.getFooterHeight());
    }

    @ModifyExpressionValue(method = {"repositionElements", "mouseClicked"}, at = @At(value = "CONSTANT", args = "intValue=252"))
    private int vanillaPlus$frameWidth(int vanillaWidth) {
        return RoomyAdvancements.frameWidth();
    }

    @ModifyExpressionValue(method = {"repositionElements", "mouseClicked"}, at = @At(value = "CONSTANT", args = "intValue=140"))
    private int vanillaPlus$frameHeight(int vanillaHeight) {
        return RoomyAdvancements.frameHeight();
    }

    @ModifyExpressionValue(method = "extractInside", at = @At(value = "CONSTANT", args = "intValue=234"))
    private int vanillaPlus$insideWidth(int vanillaWidth) {
        return RoomyAdvancements.insideWidth();
    }

    @ModifyExpressionValue(method = "extractInside", at = @At(value = "CONSTANT", args = "intValue=113"))
    private int vanillaPlus$insideHeight(int vanillaHeight) {
        return RoomyAdvancements.insideHeight();
    }

    @ModifyExpressionValue(method = "extractInside", at = @At(value = "CONSTANT", args = "intValue=117"))
    private int vanillaPlus$insideMiddleX(int vanillaMiddle) {
        return RoomyAdvancements.insideWidth() / 2;
    }

    @ModifyExpressionValue(method = "extractInside", at = @At(value = "CONSTANT", args = "intValue=56"))
    private int vanillaPlus$insideMiddleY(int vanillaMiddle) {
        return RoomyAdvancements.insideHeight() / 2;
    }

    @WrapOperation(method = "extractWindow", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lnet/minecraft/client/gui/GuiPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V"))
    private void vanillaPlus$extractFrame(GuiGraphicsExtractor graphics, GuiPipeline pipeline, Identifier texture, int x, int y,
                                          float u, float v, int frameWidth, int frameHeight, int textureWidth, int textureHeight,
                                          Operation<Void> original) {
        if (RoomyAdvancements.enabled()) {
            RoomyAdvancements.extractFrame(graphics, x, y);
        } else {
            original.call(graphics, pipeline, texture, x, y, u, v, frameWidth, frameHeight, textureWidth, textureHeight);
        }
    }

    @Inject(method = "extractTooltips", at = @At("TAIL"))
    private void vanillaPlus$extractParts(GuiGraphicsExtractor graphics, CallbackInfo callback) {
        if (selectedTab == null) {
            return;
        }
        AdvancementTabAccessor tab = (AdvancementTabAccessor) selectedTab;
        AdvancementWidget hovered = tab.vanillaPlus$hovered();
        if (hovered == null) {
            return;
        }
        AdvancementWidgetAccessor widget = (AdvancementWidgetAccessor) hovered;
        AdvancementProgress progress = widget.vanillaPlus$progress();
        if (progress == null) {
            return;
        }
        int insideLeft = leftPos + INSIDE_X;
        int iconX = insideLeft + Mth.floor(tab.vanillaPlus$scrollX()) + widget.vanillaPlus$x();
        int iconY = topPos + INSIDE_Y + Mth.floor(tab.vanillaPlus$scrollY()) + widget.vanillaPlus$y();
        AdvancementParts.extract(graphics, font, hovered.getAdvancement(), progress, iconX, iconY, widget.vanillaPlus$boxWidth());
    }
}
