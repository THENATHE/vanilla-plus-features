package com.thenathe.vanillaplus.catchup.kind;

import com.thenathe.vanillaplus.catchup.RandomTicks;
import com.thenathe.vanillaplus.catchup.Window;
import com.thenathe.vanillaplus.catchup.model.CactusColumn;
import com.thenathe.vanillaplus.config.ServerConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CactusBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Cactus columns, with flowers. A new block only grows where a cactus could stand, so cactus farms (which break the
 * new block off against a solid neighbour) are not run while unloaded and never make items; see {@link CactusColumn}.
 */
final class Cactus implements BlockKind {
    @Override
    public boolean isEnabled(ServerConfig config) {
        return config.catchUpCactus;
    }

    @Override
    public boolean covers(Block block) {
        return block instanceof CactusBlock;
    }

    @Override
    public void catchUp(Window window, BlockPos pos, BlockState state) {
        ServerLevel level = window.level();
        Block cactus = state.getBlock();
        int height = 1;
        while (height < CactusColumn.MAX_HEIGHT && level.getBlockState(pos.below(height)).is(cactus)) {
            height++;
        }
        int room = Math.max(1, CactusColumn.MAX_HEIGHT - height + 1);
        boolean[] empty = new boolean[room];
        boolean[] standable = new boolean[room];
        for (int i = 0; i < room; i++) {
            BlockPos above = pos.above(i + 1);
            empty[i] = SugarCane.isOpen(level, above);
            if (!empty[i]) {
                break;
            }
            standable[i] = couldStand(level, above);
        }
        CactusColumn column = new CactusColumn(state.getValue(CactusBlock.AGE), height, empty, standable, window.generator());
        RandomTicks.run(column, window.draws(), window.growthRate(pos), window.generator());
        BlockPos top = pos;
        for (int i = 0; i < column.grown(); i++) {
            level.setBlockAndUpdate(top.above(), cactus.defaultBlockState());
            level.setBlock(top, state.setValue(CactusBlock.AGE, 0), SugarCane.AGE_CHANGE);
            top = top.above();
        }
        if (column.flowered()) {
            level.setBlockAndUpdate(top.above(), Blocks.CACTUS_FLOWER.defaultBlockState());
        }
        BlockState topState = level.getBlockState(top);
        if (topState.is(cactus) && topState.getValue(CactusBlock.AGE) != column.age()) {
            level.setBlock(top, topState.setValue(CactusBlock.AGE, column.age()), SugarCane.AGE_CHANGE);
        }
    }

    /** Vanilla's test for a cactus standing at {@code pos} on top of the column: nothing solid or lava beside it, no liquid above. */
    private static boolean couldStand(ServerLevel level, BlockPos pos) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos beside = pos.relative(side);
            if (level.getBlockState(beside).isSolid() || level.getFluidState(beside).is(FluidTags.LAVA)) {
                return false;
            }
        }
        return !level.getBlockState(pos.above()).liquid();
    }
}
