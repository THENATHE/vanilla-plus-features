package com.thenathe.vanillaplus.mixin.catchup;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.PitcherCropBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** The pitcher plant's own growth step, which checks the light and the room for its upper half. */
@Mixin(PitcherCropBlock.class)
public interface PitcherCropBlockAccessor {
    @Invoker("grow")
    void vanillaPlus$grow(ServerLevel level, BlockState lowerState, BlockPos lowerPos, int increase);
}
