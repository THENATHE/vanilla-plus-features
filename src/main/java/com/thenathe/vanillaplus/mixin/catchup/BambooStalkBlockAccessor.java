package com.thenathe.vanillaplus.mixin.catchup;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BambooStalkBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Bamboo's own growth step, so a caught-up stalk gets vanilla's leaves and its chance of stopping. */
@Mixin(BambooStalkBlock.class)
public interface BambooStalkBlockAccessor {
    @Invoker("growBamboo")
    void vanillaPlus$growBamboo(BlockState state, Level level, BlockPos pos, RandomSource random, int height);

    @Invoker("getHeightBelowUpToMax")
    int vanillaPlus$heightBelow(BlockGetter level, BlockPos pos);
}
