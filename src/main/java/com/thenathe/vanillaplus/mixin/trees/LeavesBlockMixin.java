package com.thenathe.vanillaplus.mixin.trees;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.thenathe.vanillaplus.trees.FastLeafDecay;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fast leaf decay (see {@link FastLeafDecay}) on vanilla's leaves and every block built on them. */
@Mixin(LeavesBlock.class)
public abstract class LeavesBlockMixin {
    @Shadow
    private static BlockState updateDistance(BlockState state, LevelAccessor level, BlockPos pos) {
        throw new AssertionError();
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void vanillaPlus$decayWhenDue(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo callback) {
        if (FastLeafDecay.beforeTick(state, level, pos, random,
                () -> updateDistance(state, level, pos).getValue(LeavesBlock.DISTANCE))) {
            callback.cancel();
        }
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void vanillaPlus$startWaiting(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo callback) {
        FastLeafDecay.afterTick(level, pos, random);
    }

    /** The optional "same kind only" rule: leaves of another kind don't hold a leaf up. */
    @WrapOperation(method = "updateDistance", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/LeavesBlock;getDistanceAt(Lnet/minecraft/world/level/block/state/BlockState;)I"))
    private static int vanillaPlus$sameKindOnly(BlockState neighbour, Operation<Integer> original, @Local(argsOnly = true) BlockState leaf) {
        return FastLeafDecay.ignoresNeighbour(leaf, neighbour) ? LeavesBlock.DECAY_DISTANCE : original.call(neighbour);
    }
}
