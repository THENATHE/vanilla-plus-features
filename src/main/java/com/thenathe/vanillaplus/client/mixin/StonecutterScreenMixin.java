package com.thenathe.vanillaplus.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.thenathe.vanillaplus.client.stonecutter.RoomyStonecutter;
import com.thenathe.vanillaplus.client.stonecutter.StonecutterLayout;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.inventory.SlotGroup;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.StonecutterScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.StonecutterMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The roomier stonecutter screen; see {@link RoomyStonecutter}. */
@Mixin(StonecutterScreen.class)
abstract class StonecutterScreenMixin extends AbstractContainerScreen<StonecutterMenu> {
    /** Where vanilla puts the "Inventory" label. */
    private static final int VANILLA_INVENTORY_LABEL_X = 8;

    @Unique
    private int vanillaPlus$columns = StonecutterLayout.VANILLA_COLUMNS;

    @Unique
    private boolean vanillaPlus$relayoutButtons;

    @Shadow
    private void initButtons() {
    }

    private StonecutterScreenMixin(StonecutterMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Inject(method = "init", at = @At("HEAD"))
    private void vanillaPlus$sizeOnOpen(CallbackInfo callback) {
        vanillaPlus$applyColumns(RoomyStonecutter.columns(width));
    }

    /** A resize may fit a different number of columns; the recipe buttons are then laid out again. */
    @Inject(method = "repositionElements", at = @At("HEAD"))
    private void vanillaPlus$sizeOnResize(CallbackInfo callback) {
        int columns = RoomyStonecutter.columns(width);
        if (columns != vanillaPlus$columns) {
            vanillaPlus$applyColumns(columns);
            vanillaPlus$relayoutButtons = true;
        }
    }

    @Inject(method = "repositionElements", at = @At("TAIL"))
    private void vanillaPlus$relayout(CallbackInfo callback) {
        if (vanillaPlus$relayoutButtons) {
            vanillaPlus$relayoutButtons = false;
            initButtons();
        }
    }

    @Unique
    private void vanillaPlus$applyColumns(int columns) {
        vanillaPlus$columns = columns;
        ((AbstractContainerScreenAccessor) this).vanillaPlus$setImageWidth(StonecutterLayout.imageWidth(columns));
        inventoryLabelX = VANILLA_INVENTORY_LABEL_X + StonecutterLayout.extraWidth(columns) / 2;
    }

    /** The output slot moves right with the recipe panel; the inventory stays centred. */
    @Override
    protected void updateSlotWidgets() {
        super.updateSlotWidgets();
        int extra = StonecutterLayout.extraWidth(vanillaPlus$columns);
        if (extra == 0) {
            return;
        }
        for (GuiEventListener child : children()) {
            if (child instanceof SlotGroup group) {
                for (SlotWidget widget : group.children()) {
                    Slot slot = widget.slot();
                    if (slot.index == StonecutterMenu.RESULT_SLOT) {
                        widget.setX(widget.getX() + extra);
                    } else if (slot.container instanceof Inventory) {
                        widget.setX(widget.getX() + extra / 2);
                    }
                }
            }
        }
    }

    @WrapOperation(method = "extractBackground", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lnet/minecraft/client/gui/GuiPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V"))
    private void vanillaPlus$extractWiderBackground(GuiGraphicsExtractor graphics, GuiPipeline pipeline, Identifier texture, int x, int y,
                                                    float u, float v, int width, int height, int textureWidth, int textureHeight,
                                                    Operation<Void> original) {
        int extra = StonecutterLayout.extraWidth(vanillaPlus$columns);
        if (extra > 0) {
            RoomyStonecutter.extractBackground(graphics, x, y, extra);
        } else {
            original.call(graphics, pipeline, texture, x, y, u, v, width, height, textureWidth, textureHeight);
        }
    }

    @ModifyArg(method = "initButtons", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/layouts/GridLayout;createRowHelper(I)Lnet/minecraft/client/gui/layouts/GridLayout$RowHelper;"))
    private int vanillaPlus$recipeColumns(int vanillaColumns) {
        return vanillaPlus$columns;
    }

    @ModifyArg(method = "createScrollableLayout", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/narration/GroupNarration;grid(ILjava/lang/String;)Lnet/minecraft/client/gui/narration/GroupNarration;"))
    private int vanillaPlus$narratedColumns(int vanillaColumns) {
        return vanillaPlus$columns;
    }

    @ModifyArg(method = "createScrollableLayout", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/ScrollableLayout;setMinWidth(I)V"))
    private int vanillaPlus$recipeAreaWidth(int vanillaWidth) {
        return vanillaPlus$columns * StonecutterLayout.COLUMN_WIDTH;
    }

    @Inject(method = "containerChanged", at = @At("TAIL"))
    private void vanillaPlus$rememberRecipe(CallbackInfo callback) {
        RoomyStonecutter.containerChanged(menu);
    }

    /** Vanilla's "Repeat Recipe" key refills the input here, as it repeats a recipe in crafting screens. */
    @Override
    public boolean keyPressed(KeyEvent event) {
        if (minecraft.options.keyRepeatRecipeOrTrade.matches(event) && RoomyStonecutter.refill(menu, event.hasShiftDown())) {
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (minecraft.options.keyRepeatRecipeOrTrade.matchesMouse(event) && RoomyStonecutter.refill(menu, event.hasShiftDown())) {
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }
}
