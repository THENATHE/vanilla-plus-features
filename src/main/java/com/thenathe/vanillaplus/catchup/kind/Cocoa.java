package com.thenathe.vanillaplus.catchup.kind;

import com.thenathe.vanillaplus.catchup.Window;
import com.thenathe.vanillaplus.config.ServerConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Cocoa pods: one age in five random ticks, needing no light. */
final class Cocoa extends StagedPlant {
    private static final double CHANCE = 1.0 / 5;

    @Override
    public boolean isEnabled(ServerConfig config) {
        return config.catchUpCocoa;
    }

    @Override
    public boolean covers(Block block) {
        return block instanceof CocoaBlock;
    }

    @Override
    public void catchUp(Window window, BlockPos pos, BlockState state) {
        int age = state.getValue(CocoaBlock.AGE);
        int grown = grownAge(window, pos, age, CocoaBlock.MAX_AGE, CHANCE);
        if (grown > age) {
            window.level().setBlock(pos, state.setValue(CocoaBlock.AGE, grown), Block.UPDATE_CLIENTS);
        }
    }
}
