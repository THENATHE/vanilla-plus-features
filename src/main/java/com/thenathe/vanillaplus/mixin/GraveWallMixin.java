package com.thenathe.vanillaplus.mixin;

import com.thenathe.vanillaplus.graves.GraveBlocks;
import com.thenathe.vanillaplus.graves.Graves;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Keeps a grave's wall state fixed. A neighbour changing would otherwise reshape it into an ordinary wall, and a
 * bucket could fill or empty it. On the server this applies where a grave is; on a client with the mod it applies
 * to every grave-shaped wall, so the client doesn't predict a change the server will undo. Vanilla never makes
 * that shape itself (see {@link GraveBlocks}).
 */
@Mixin(WallBlock.class)
abstract class GraveWallMixin extends Block implements SimpleWaterloggedBlock {
    private GraveWallMixin(Properties properties) {
        super(properties);
    }

    @Inject(method = "updateShape", at = @At("HEAD"), cancellable = true)
    private void vanillaPlus$keepGraveShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
                                            Direction directionToNeighbour, BlockPos neighbourPos, BlockState neighbourState,
                                            RandomSource random, CallbackInfoReturnable<BlockState> callback) {
        if (!vanillaPlus$isGrave(state, level, pos)) {
            return;
        }
        if (state.getValue(WallBlock.WATERLOGGED)) {
            ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        if (level instanceof ServerLevel serverLevel) {
            // The neighbour's owner may have predicted the reshaped wall; send them the grave as it really is.
            serverLevel.getChunkSource().blockChanged(pos);
        }
        callback.setReturnValue(state);
    }

    @Override
    public boolean canPlaceLiquid(LivingEntity user, BlockGetter level, BlockPos pos, BlockState state, FluidState fluidState) {
        return !vanillaPlus$isGrave(state, level, pos)
                && SimpleWaterloggedBlock.super.canPlaceLiquid(user, level, pos, state, fluidState);
    }

    @Override
    public boolean placeLiquid(LevelAccessor level, BlockPos pos, BlockState state, FluidState fluidState) {
        return !vanillaPlus$isGrave(state, level, pos) && SimpleWaterloggedBlock.super.placeLiquid(level, pos, state, fluidState);
    }

    @Override
    public ItemStack pickupBlock(LivingEntity user, LevelAccessor level, BlockPos pos, BlockState state) {
        if (vanillaPlus$isGrave(state, level, pos)) {
            return ItemStack.EMPTY;
        }
        return SimpleWaterloggedBlock.super.pickupBlock(user, level, pos, state);
    }

    @Unique
    private static boolean vanillaPlus$isGrave(BlockState state, BlockGetter level, BlockPos pos) {
        if (!GraveBlocks.hasGraveShape(state)) {
            return false;
        }
        if (level instanceof Level realLevel && realLevel.isClientSide()) {
            return true;
        }
        return level instanceof ServerLevel serverLevel && Graves.at(serverLevel, pos) != null;
    }
}
