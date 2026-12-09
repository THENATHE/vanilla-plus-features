package com.thenathe.vanillaplus.catchup.kind;

import com.thenathe.vanillaplus.catchup.RandomTicks;
import com.thenathe.vanillaplus.catchup.Window;
import com.thenathe.vanillaplus.config.ServerConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.MangrovePropaguleBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Saplings and mangrove propagules. A sapling advances on one random tick in seven while the block above it has
 * light of 9, counting the sky's darkening at the time; the first advance readies it, the next grows the tree
 * through vanilla's own tree growth. A planted propagule needs no light, and a hanging one just ripens.
 */
final class Saplings implements BlockKind {
    private static final double CHANCE = 1.0 / 7;
    /**
     * A tree that has no room fails, and vanilla tries again on each later success; a few tries cover trees whose
     * random shape decides whether they fit, without growing the cost for saplings that can never grow.
     */
    private static final int MOST_TREE_TRIES = 4;
    private static final int HANGING_MAX_AGE = 4;

    @Override
    public boolean isEnabled(ServerConfig config) {
        return config.catchUpSaplings;
    }

    @Override
    public boolean covers(Block block) {
        return block instanceof SaplingBlock;
    }

    @Override
    public boolean isHeavy(BlockState state) {
        // A hanging propagule only ripens; anything else may grow a tree.
        return !(state.getBlock() instanceof MangrovePropaguleBlock && state.getValue(MangrovePropaguleBlock.HANGING));
    }

    @Override
    public void catchUp(Window window, BlockPos pos, BlockState state) {
        ServerLevel level = window.level();
        boolean propagule = state.getBlock() instanceof MangrovePropaguleBlock;
        if (propagule && state.getValue(MangrovePropaguleBlock.HANGING)) {
            int age = state.getValue(MangrovePropaguleBlock.AGE);
            int grown = StagedPlant.grownAge(window, pos, age, HANGING_MAX_AGE, 1);
            if (grown > age) {
                level.setBlock(pos, state.setValue(MangrovePropaguleBlock.AGE, grown), Block.UPDATE_CLIENTS);
            }
            return;
        }
        long remaining = propagule ? window.draws() : window.daylightDraws(pos.above());
        double chance = CHANCE * window.growthRate(pos);
        int treeTries = 0;
        while (treeTries < MOST_TREE_TRIES) {
            long wait = RandomTicks.drawsUntilGrowth(chance, window.generator());
            if (wait > remaining) {
                return;
            }
            remaining -= wait;
            BlockState current = level.getBlockState(pos);
            if (!(current.getBlock() instanceof SaplingBlock sapling)) {
                return;
            }
            boolean ready = current.getValue(SaplingBlock.STAGE) == 1;
            sapling.advanceTree(level, pos, current, window.random());
            if (ready) {
                treeTries++;
                if (!level.getBlockState(pos).is(current.getBlock())) {
                    return;
                }
            }
        }
    }
}
