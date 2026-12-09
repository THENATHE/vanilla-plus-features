package com.thenathe.vanillaplus.mixin.catchup;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Vanilla's own growth speed for crops, stems and pitcher plants: farmland, water and spacing. */
@Mixin(CropBlock.class)
public interface CropBlockAccessor {
    @Invoker("getGrowthSpeed")
    static float vanillaPlus$growthSpeed(Block type, BlockGetter level, BlockPos pos) {
        throw new AssertionError();
    }
}
