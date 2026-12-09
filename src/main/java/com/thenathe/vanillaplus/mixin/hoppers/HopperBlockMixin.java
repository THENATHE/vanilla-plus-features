package com.thenathe.vanillaplus.mixin.hoppers;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.thenathe.vanillaplus.config.ServerConfig;
import com.thenathe.vanillaplus.hoppers.HopperModules;
import com.thenathe.vanillaplus.hoppers.ModuleHopper;
import com.thenathe.vanillaplus.hoppers.ModuleLayout;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A comparator reading a hopper with modules counts only the hopper's working slots. */
@Mixin(HopperBlock.class)
public abstract class HopperBlockMixin {
    @WrapOperation(method = "getAnalogOutputSignal", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/inventory/AbstractContainerMenu;getRedstoneSignalFromBlockEntity(Lnet/minecraft/world/level/block/entity/BlockEntity;)I"))
    private int vanillaPlus$workingSlotsOnly(BlockEntity blockEntity, Operation<Integer> original) {
        if (blockEntity instanceof ModuleHopper hopper) {
            byte layout = hopper.vanillaPlus$activeLayout();
            if (layout != ModuleLayout.NONE && ServerConfig.get().hopperModuleComparators) {
                return HopperModules.comparatorSignal((Container) blockEntity, layout);
            }
        }
        return original.call(blockEntity);
    }
}
