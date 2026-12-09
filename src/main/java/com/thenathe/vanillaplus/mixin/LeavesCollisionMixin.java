package com.thenathe.vanillaplus.mixin;

import com.thenathe.vanillaplus.leaves.RideThroughLeaves;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Leaves have no collision for a steered mount that may ride through them (see {@link RideThroughLeaves}), except
 * leaves below its feet, so it can still stand on a canopy. Vanilla leaves only use the default full-block shape;
 * the camera's visual shape follows this one too.
 */
@Mixin(LeavesBlock.class)
abstract class LeavesCollisionMixin extends Block {
    private LeavesCollisionMixin(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape shape = super.getCollisionShape(state, level, pos, context);
        // The cheap switch check comes first: with the feature off this is all leaves cost.
        if (context instanceof EntityCollisionContext entityContext && entityContext.getEntity() != null
                && RideThroughLeaves.passesThrough(entityContext.getEntity()) && !context.isAbove(shape, pos, false)) {
            return Shapes.empty();
        }
        return shape;
    }
}
