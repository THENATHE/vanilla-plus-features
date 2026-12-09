package com.thenathe.vanillaplus.mixin;

import com.thenathe.vanillaplus.graves.Graves;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Pistons treat a grave like obsidian, so they never move it or copy it somewhere else. */
@Mixin(PistonBaseBlock.class)
abstract class GravePistonMixin {
    @Inject(method = "isPushable", at = @At("HEAD"), cancellable = true)
    private static void vanillaPlus$gravesStay(BlockState state, Level level, BlockPos pos, Direction direction,
                                              boolean allowDestroyable, Direction connectionDirection,
                                              CallbackInfoReturnable<Boolean> callback) {
        if (Graves.isProtected(level, pos)) {
            callback.setReturnValue(false);
        }
    }
}
