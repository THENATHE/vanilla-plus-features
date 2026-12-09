package com.thenathe.vanillaplus.catchup.kind;

import com.thenathe.vanillaplus.catchup.RandomTicks;
import com.thenathe.vanillaplus.catchup.Window;
import com.thenathe.vanillaplus.catchup.model.CaneColumn;
import com.thenathe.vanillaplus.config.ServerConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SugarCaneBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Sugar cane columns, grown from the top block up to three high. New blocks only ever go into air, so a column under
 * a block stops below it and never replaces anything.
 */
final class SugarCane implements BlockKind {
    /** Vanilla's flags for a change of age only. */
    static final int AGE_CHANGE = Block.UPDATE_INVISIBLE | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS;

    @Override
    public boolean isEnabled(ServerConfig config) {
        return config.catchUpSugarCane;
    }

    @Override
    public boolean covers(Block block) {
        return block instanceof SugarCaneBlock;
    }

    @Override
    public void catchUp(Window window, BlockPos pos, BlockState state) {
        ServerLevel level = window.level();
        Block cane = state.getBlock();
        int height = 1;
        while (height < CaneColumn.MAX_HEIGHT && level.getBlockState(pos.below(height)).is(cane)) {
            height++;
        }
        int emptyAbove = 0;
        while (height + emptyAbove < CaneColumn.MAX_HEIGHT && isOpen(level, pos.above(emptyAbove + 1))) {
            emptyAbove++;
        }
        if (emptyAbove == 0) {
            return;
        }
        CaneColumn column = new CaneColumn(state.getValue(SugarCaneBlock.AGE), height, emptyAbove);
        RandomTicks.run(column, window.draws(), window.growthRate(pos), window.generator());
        BlockPos top = pos;
        for (int i = 0; i < column.grown(); i++) {
            level.setBlockAndUpdate(top.above(), cane.defaultBlockState());
            level.setBlock(top, state.setValue(SugarCaneBlock.AGE, 0), AGE_CHANGE);
            top = top.above();
        }
        BlockState topState = level.getBlockState(top);
        if (topState.is(cane) && topState.getValue(SugarCaneBlock.AGE) != column.age()) {
            level.setBlock(top, topState.setValue(SugarCaneBlock.AGE, column.age()), AGE_CHANGE);
        }
    }

    static boolean isOpen(ServerLevel level, BlockPos pos) {
        return level.isInsideBuildHeight(pos) && level.isEmptyBlock(pos);
    }
}
