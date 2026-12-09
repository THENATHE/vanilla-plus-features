package com.thenathe.vanillaplus.mixin.hoppers;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.thenathe.vanillaplus.hoppers.HopperModules;
import com.thenathe.vanillaplus.hoppers.ModuleHopper;
import com.thenathe.vanillaplus.hoppers.ModuleLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.Hopper;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Hopper modules on the hopper itself. The module layout is cached in one byte, worked out again only when slot 2
 * or 3 is set or emptied and when the hopper loads. Every hook starts from that byte, and a hopper with no module
 * leaves each one at once for vanilla's own code.
 */
@Mixin(HopperBlockEntity.class)
public abstract class HopperBlockEntityMixin extends RandomizableContainerBlockEntity implements ModuleHopper {
    @Unique private byte vanillaPlus$layout = ModuleLayout.NONE;

    protected HopperBlockEntityMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Unique
    private void vanillaPlus$refreshLayout() {
        vanillaPlus$layout = HopperModules.layoutOf(this);
    }

    @Override
    public byte vanillaPlus$activeLayout() {
        byte layout = vanillaPlus$layout;
        if (layout == ModuleLayout.NONE) {
            return ModuleLayout.NONE;
        }
        // A module never changes in place, but a slot can be emptied without setItem (clearing the hopper, for one).
        if (!HopperModules.stillHolds(this, layout)) {
            vanillaPlus$refreshLayout();
            layout = vanillaPlus$layout;
        }
        return HopperModules.enabled() ? layout : ModuleLayout.NONE;
    }

    @Inject(method = "setItem", at = @At("TAIL"))
    private void vanillaPlus$noteSet(int slot, ItemStack stack, CallbackInfo callback) {
        if (slot == ModuleLayout.PULL_SLOT || slot == ModuleLayout.FILTER_SLOT) {
            vanillaPlus$refreshLayout();
        }
    }

    @Inject(method = "removeItem", at = @At("TAIL"))
    private void vanillaPlus$noteRemoved(int slot, int count, CallbackInfoReturnable<ItemStack> callback) {
        if (slot == ModuleLayout.PULL_SLOT || slot == ModuleLayout.FILTER_SLOT) {
            vanillaPlus$refreshLayout();
        }
    }

    @Inject(method = "loadAdditional", at = @At("TAIL"))
    private void vanillaPlus$noteLoaded(ValueInput input, CallbackInfo callback) {
        vanillaPlus$refreshLayout();
    }

    @Inject(method = "setItems", at = @At("TAIL"))
    private void vanillaPlus$noteReplaced(NonNullList<ItemStack> replacement, CallbackInfo callback) {
        vanillaPlus$refreshLayout();
    }

    /** Hoppers, droppers, pipes and the {@code /loot} command ask this before putting an item into a slot. */
    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        if (HopperModules.refusedByEveryHopper(stack)) {
            return false;
        }
        byte layout = vanillaPlus$activeLayout();
        return layout == ModuleLayout.NONE || HopperModules.automationMayInsert(this, layout, slot, stack);
    }

    /** Hoppers and hopper minecarts below, and pipes, ask this before taking an item out of a slot. */
    @Override
    public boolean canTakeItem(Container into, int slot, ItemStack stack) {
        byte layout = vanillaPlus$activeLayout();
        return layout == ModuleLayout.NONE || ModuleLayout.automationMayTake(layout, slot, stack.getCount());
    }

    /**
     * The hopper's own push. With modules in place it runs {@link HopperModules#ejectAroundLocks} instead, which
     * leaves locked slots alone; the whole method is wrapped so this also holds when another mod (Lithium, for one)
     * has replaced the push. A hopper without modules runs the original, whoever wrote it.
     */
    @WrapMethod(method = "ejectItems")
    private static boolean vanillaPlus$pushAroundLocks(Level level, BlockPos pos, HopperBlockEntity self, Operation<Boolean> original) {
        byte layout = ((ModuleHopper) self).vanillaPlus$activeLayout();
        if (layout == ModuleLayout.NONE) {
            return original.call(level, pos, self);
        }
        return HopperModules.ejectAroundLocks(level, pos, self, layout);
    }

    /** A pull module also collects items lying on the block above the hopper. */
    @Inject(method = "suckInItems", at = @At("HEAD"), cancellable = true)
    private static void vanillaPlus$pullThroughBlock(Level level, Hopper hopper, CallbackInfoReturnable<Boolean> callback) {
        if (hopper instanceof ModuleHopper modules && ModuleLayout.pulls(modules.vanillaPlus$activeLayout())) {
            Boolean pulled = HopperModules.pullThroughBlock(level, (HopperBlockEntity) hopper);
            if (pulled != null) {
                callback.setReturnValue(pulled);
            }
        }
    }
}
