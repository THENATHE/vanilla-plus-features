package com.thenathe.vanillaplus.mixin.hoppers;

import com.thenathe.vanillaplus.hoppers.HopperModules;
import com.thenathe.vanillaplus.hoppers.ModuleLayout;
import com.thenathe.vanillaplus.hoppers.ModuleSlot;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.HopperMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The hopper screen's side of hopper modules: its five slots know the module rules, shift-clicking skips the locked
 * slots, and double-click collecting leaves modules and the filter item alone. The same rules apply in a hopper
 * minecart's screen, which looks the same to the client, though modules do nothing there.
 */
@Mixin(HopperMenu.class)
public abstract class HopperMenuMixin extends AbstractContainerMenu {
    @Shadow @Final private Container hopper;
    @Unique private boolean vanillaPlus$clientSide;

    protected HopperMenuMixin() {
        super(null, 0);
    }

    @Inject(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/Container;)V", at = @At("TAIL"))
    private void vanillaPlus$moduleSlots(int containerId, Inventory inventory, Container hopperContainer, CallbackInfo callback) {
        vanillaPlus$clientSide = inventory.player.level().isClientSide();
        for (int index = 0; index < HopperMenu.CONTAINER_SIZE; index++) {
            Slot installed = slots.get(index);
            Slot slot = new ModuleSlot(hopperContainer, index, installed.x, installed.y, installed.getSection(), vanillaPlus$clientSide);
            slot.index = index;
            slots.set(index, slot);
        }
    }

    /** Shift-clicking from the inventory: modules go only to their own slot, other items skip the locked slots. */
    @Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
    private void vanillaPlus$quickMoveIntoWorkingSlots(Player player, int slotIndex, CallbackInfoReturnable<ItemStack> callback) {
        if (slotIndex < HopperMenu.CONTAINER_SIZE || !HopperModules.rulesActive(vanillaPlus$clientSide)) {
            return;
        }
        Slot slot = slots.get(slotIndex);
        if (!slot.hasItem()) {
            return;
        }
        ItemStack stack = slot.getItem();
        boolean[] targets = HopperModules.shiftClickTargets(hopper, stack);
        boolean everySlot = true;
        for (boolean target : targets) {
            everySlot &= target;
        }
        if (everySlot) {
            return;
        }

        ItemStack clicked = stack.copy();
        boolean moved = false;
        int start = 0;
        while (start < ModuleLayout.SLOTS) {
            if (!targets[start]) {
                start++;
                continue;
            }
            int end = start;
            while (end < ModuleLayout.SLOTS && targets[end]) {
                end++;
            }
            moved |= moveItemStackTo(stack, start, end, false);
            start = end;
        }
        if (!moved) {
            callback.setReturnValue(ItemStack.EMPTY);
            return;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        callback.setReturnValue(clicked);
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack carried, Slot target) {
        if (target.container == hopper && HopperModules.rulesActive(vanillaPlus$clientSide)
                && HopperModules.lockedForPickAll(hopper, target.getContainerSlot())) {
            return false;
        }
        return super.canTakeItemForPickAll(carried, target);
    }
}
