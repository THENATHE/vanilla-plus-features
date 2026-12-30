package com.thenathe.vanillaplus.client.mixin;

import com.thenathe.vanillaplus.client.VanillaPlusClient;
import com.thenathe.vanillaplus.portable.PortableKind;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.CreativeModeTab;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The creative inventory changes items on the client and never sends clicks, so a right-click on a shulker box,
 * ender chest or crafting station there becomes an open request to the server instead.
 */
@Mixin(CreativeModeInventoryScreen.class)
public abstract class CreativeModeInventoryScreenMixin {
    @Shadow private static CreativeModeTab selectedTab;

    @Inject(method = "slotClicked", at = @At("HEAD"), cancellable = true)
    private void vanillaPlus$openFromCreative(@Nullable SlotWidget slotWidget, int slotId, int buttonNum, ContainerInput input,
                                              CallbackInfo callback) {
        Minecraft minecraft = Minecraft.getInstance();
        Slot slot = slotWidget != null ? slotWidget.slot() : null;
        if (slot == null || buttonNum != 1 || input != ContainerInput.PICKUP || minecraft.player == null
                || !minecraft.player.containerMenu.getCarried().isEmpty()
                || slot.container != minecraft.player.getInventory()) {
            return;
        }
        PortableKind kind = PortableKind.of(slot.getItem());
        if (kind == null) {
            return;
        }
        // On the inventory tab the slots wrap the survival inventory menu, numbered by that menu's slot order.
        int index = selectedTab.getType() == CreativeModeTab.Type.INVENTORY
                ? minecraft.player.inventoryMenu.getSlot(slot.getContainerSlot()).getContainerSlot()
                : slot.getContainerSlot();
        boolean storageSlot = index >= 0 && index < Inventory.INVENTORY_SIZE || index == Inventory.SLOT_OFFHAND;
        if (storageSlot && VanillaPlusClient.openFromCreativeSlot(kind, index)) {
            callback.cancel();
        }
    }
}
