package com.thenathe.vanillaplus.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.thenathe.vanillaplus.features.AnvilLimit;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.client.gui.screens.inventory.ItemCombinerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AnvilMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Shows the price instead of "Too Expensive!" whenever the anvil gives a result: outside creative it only does so from 40
 * levels on if the limit is lifted, by this mod or another one.
 */
@Mixin(AnvilScreen.class)
abstract class AnvilScreenMixin extends ItemCombinerScreen<AnvilMenu> {
    protected AnvilScreenMixin(AnvilMenu menu, Inventory inventory, Component title, Identifier background) {
        super(menu, inventory, title, background);
    }

    @ModifyExpressionValue(method = "extractLabels", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;hasInfiniteMaterials()Z"))
    private boolean vanillaPlus$showAnyPrice(boolean inCreative) {
        return inCreative || menu.getSlot(AnvilMenu.RESULT_SLOT).hasItem();
    }

    /** A long price reaches over the word "Inventory" on the same line, which is left out for as long as it does. */
    @WrapOperation(method = "extractLabels", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/inventory/ItemCombinerScreen;extractLabels(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"))
    private void vanillaPlus$makeRoomForThePrice(AnvilScreen screen, GuiGraphicsExtractor graphics, Operation<Void> original) {
        int labelY = inventoryLabelY;
        if (vanillaPlus$priceReachesTheLabel()) {
            // Below the window, where nothing is seen of it.
            inventoryLabelY = height;
        }
        original.call(screen, graphics);
        inventoryLabelY = labelY;
    }

    @Unique
    private boolean vanillaPlus$priceReachesTheLabel() {
        int price = menu.getCost();
        if (price < AnvilLimit.VANILLA_LIMIT || !menu.getSlot(AnvilMenu.RESULT_SLOT).hasItem()) {
            return false;
        }
        // The game ends the price 10 pixels from the right, on a background that starts 2 pixels before it.
        int priceLeft = imageWidth - 12 - font.width(Component.translatable("container.repair.cost", price));
        return priceLeft <= inventoryLabelX + font.width(playerInventoryTitle);
    }
}
