package com.thenathe.vanillaplus.mixin;

import com.thenathe.vanillaplus.features.GrindstoneOperations;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.GrindstoneMenu;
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
 * Adds the grindstone operations in {@link GrindstoneOperations}. The input and result slots are replaced by
 * wrappers that hand every input the extras don't use back to the slots that were there before.
 */
@Mixin(value = GrindstoneMenu.class, priority = 1100)
public abstract class GrindstoneMenuMixin extends AbstractContainerMenu {
    @Shadow @Final private Container resultSlots;
    @Shadow @Final private Container repairSlots;
    @Shadow @Final private ContainerLevelAccess access;
    @Unique private Player vanillaPlus$owner;
    @Unique private GrindstoneOperations.Operation vanillaPlus$shown;

    protected GrindstoneMenuMixin() {
        super(null, 0);
    }

    @Unique
    private GrindstoneOperations.Operation vanillaPlus$current() {
        return vanillaPlus$owner == null ? null
                : GrindstoneOperations.match(vanillaPlus$owner, repairSlots.getItem(0), repairSlots.getItem(1));
    }

    /** The result slot may only give what it showed; a change in between makes the player look again. */
    @Unique
    private boolean vanillaPlus$stale(GrindstoneOperations.Operation current) {
        return vanillaPlus$shown != null && (current == null || !current.sameAs(vanillaPlus$shown));
    }

    @Inject(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/inventory/ContainerLevelAccess;)V",
            at = @At("TAIL"))
    private void vanillaPlus$installSlots(int containerId, Inventory inventory, ContainerLevelAccess levelAccess, CallbackInfo callback) {
        vanillaPlus$owner = inventory.player;
        for (int index = 0; index < 2; index++) {
            Slot installed = slots.get(index);
            Slot input = new Slot(repairSlots, index, installed.x, installed.y, installed.getSection()) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return GrindstoneOperations.acceptsExtra(stack) || installed.mayPlace(stack);
                }
            };
            input.index = index;
            slots.set(index, input);
        }

        Slot installed = slots.get(GrindstoneMenu.RESULT_SLOT);
        Slot result = new Slot(resultSlots, GrindstoneMenu.RESULT_SLOT, installed.x, installed.y, installed.getSection()) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }

            @Override
            public boolean mayPickup(Player player) {
                GrindstoneOperations.Operation current = vanillaPlus$current();
                if (vanillaPlus$stale(current)) {
                    return false;
                }
                return current == null ? installed.mayPickup(player) : GrindstoneOperations.canTake(player, current);
            }

            @Override
            public ItemStack remove(int amount) {
                GrindstoneOperations.Operation current = vanillaPlus$current();
                ItemStack taken = super.remove(amount);
                // The slot shows a preview (with the cost line); the player gets the real item.
                return current == null || taken.isEmpty() ? taken : current.result().copyWithCount(taken.getCount());
            }

            @Override
            public void onTake(Player player, ItemStack carried) {
                GrindstoneOperations.Operation current = vanillaPlus$current();
                if (current == null) {
                    installed.onTake(player, carried);
                    return;
                }
                GrindstoneOperations.take(player, repairSlots, current);
                access.execute((level, pos) -> level.levelEvent(1042, pos, 0));
            }
        };
        result.index = GrindstoneMenu.RESULT_SLOT;
        slots.set(GrindstoneMenu.RESULT_SLOT, result);
    }

    @Inject(method = "computeResult", at = @At("HEAD"), cancellable = true)
    private void vanillaPlus$preview(ItemStack top, ItemStack bottom, CallbackInfoReturnable<ItemStack> callback) {
        GrindstoneOperations.Operation operation = vanillaPlus$owner == null ? null
                : GrindstoneOperations.match(vanillaPlus$owner, top, bottom);
        vanillaPlus$shown = operation;
        if (operation != null) {
            callback.setReturnValue(operation.preview().copy());
        } else if (GrindstoneOperations.blocksVanillaMerge(top, bottom)) {
            callback.setReturnValue(ItemStack.EMPTY);
        }
    }

    @Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
    private void vanillaPlus$quickMoveResult(Player player, int index, CallbackInfoReturnable<ItemStack> callback) {
        if (index != GrindstoneMenu.RESULT_SLOT) {
            return;
        }
        GrindstoneOperations.Operation current = vanillaPlus$current();
        if (current == null) {
            if (vanillaPlus$shown != null) {
                callback.setReturnValue(ItemStack.EMPTY);
            }
            return;
        }
        if (vanillaPlus$stale(current) || vanillaPlus$shown == null || !GrindstoneOperations.canTake(player, current)) {
            callback.setReturnValue(ItemStack.EMPTY);
            return;
        }
        ItemStack output = current.result().copy();
        ItemStack moved = output.copy();
        // Every result here is a single item, so it either moves whole or not at all.
        if (!moveItemStackTo(output, 3, 39, true) || !output.isEmpty()) {
            callback.setReturnValue(ItemStack.EMPTY);
            return;
        }
        resultSlots.setItem(0, ItemStack.EMPTY);
        GrindstoneOperations.take(player, repairSlots, current);
        access.execute((level, pos) -> level.levelEvent(1042, pos, 0));
        callback.setReturnValue(moved);
    }
}
