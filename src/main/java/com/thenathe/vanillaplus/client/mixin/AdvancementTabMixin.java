package com.thenathe.vanillaplus.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.thenathe.vanillaplus.client.advancements.RoomyAdvancements;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A tab's view uses the window's current inside size, and settles again when that size changes. */
@Mixin(AdvancementTab.class)
abstract class AdvancementTabMixin {
    private static final int TILE_SIZE = 16;

    @Shadow
    private double scrollX;

    @Shadow
    private double scrollY;

    @Shadow
    private int minX;

    @Shadow
    private int minY;

    @Shadow
    private int maxX;

    @Shadow
    private int maxY;

    @Unique
    private int vanillaPlus$fittedWidth = -1;

    @Unique
    private int vanillaPlus$fittedHeight = -1;

    @ModifyExpressionValue(method = {"tick", "extractContents", "extractTooltips", "scroll", "canScrollHorizontally"},
            at = @At(value = "CONSTANT", args = "intValue=234"))
    private int vanillaPlus$insideWidth(int vanillaWidth) {
        return RoomyAdvancements.insideWidth();
    }

    @ModifyExpressionValue(method = {"tick", "extractContents", "extractTooltips", "scroll", "canScrollVertically"},
            at = @At(value = "CONSTANT", args = "intValue=113"))
    private int vanillaPlus$insideHeight(int vanillaHeight) {
        return RoomyAdvancements.insideHeight();
    }

    @ModifyExpressionValue(method = "centerIfNeeded", at = @At(value = "CONSTANT", args = "intValue=117"))
    private int vanillaPlus$middleX(int vanillaMiddle) {
        return RoomyAdvancements.insideWidth() / 2;
    }

    @ModifyExpressionValue(method = "centerIfNeeded", at = @At(value = "CONSTANT", args = "intValue=56"))
    private int vanillaPlus$middleY(int vanillaMiddle) {
        return RoomyAdvancements.insideHeight() / 2;
    }

    /** The background tiles: one more column and row than fit, as vanilla draws, so scrolling never shows a gap. */
    @ModifyExpressionValue(method = "extractContents", at = @At(value = "CONSTANT", args = "intValue=15"))
    private int vanillaPlus$lastTileColumn(int vanillaColumn) {
        return RoomyAdvancements.insideWidth() / TILE_SIZE + 1;
    }

    @ModifyExpressionValue(method = "extractContents", at = @At(value = "CONSTANT", args = "intValue=8"))
    private int vanillaPlus$lastTileRow(int vanillaRow) {
        return RoomyAdvancements.insideHeight() / TILE_SIZE + 1;
    }

    /**
     * After the window changes size, a tree that now fits is centred again, and one that still scrolls is kept
     * within its edges.
     */
    @Inject(method = "extractContents", at = @At("HEAD"))
    private void vanillaPlus$fitView(GuiGraphicsExtractor graphics, int windowLeft, int windowTop, CallbackInfo callback) {
        int width = RoomyAdvancements.insideWidth();
        int height = RoomyAdvancements.insideHeight();
        if (width == vanillaPlus$fittedWidth && height == vanillaPlus$fittedHeight) {
            return;
        }
        vanillaPlus$fittedWidth = width;
        vanillaPlus$fittedHeight = height;
        if (minX > maxX || minY > maxY) {
            return;
        }
        if (maxX - minX > width) {
            scrollX = Math.clamp(scrollX, Math.min(0, -(maxX - width)), 0);
        } else {
            scrollX = width / 2 - (maxX + minX) / 2;
        }
        if (maxY - minY > height) {
            scrollY = Math.clamp(scrollY, Math.min(0, -(maxY - height)), 0);
        } else {
            scrollY = height / 2 - (maxY + minY) / 2;
        }
    }
}
