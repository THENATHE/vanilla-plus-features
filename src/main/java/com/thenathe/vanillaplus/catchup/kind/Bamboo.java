package com.thenathe.vanillaplus.catchup.kind;

import com.thenathe.vanillaplus.catchup.GrowthSteps;
import com.thenathe.vanillaplus.catchup.RandomTicks;
import com.thenathe.vanillaplus.catchup.Window;
import com.thenathe.vanillaplus.config.ServerConfig;
import com.thenathe.vanillaplus.mixin.catchup.BambooSaplingBlockAccessor;
import com.thenathe.vanillaplus.mixin.catchup.BambooStalkBlockAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.BambooSaplingBlock;
import net.minecraft.world.level.block.BambooStalkBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Bamboo shoots and stalks. The top grows on one random tick in three with air and light of 9 above it, up to
 * sixteen high, through vanilla's own growth step, so leaves and the chance of a stalk stopping early are its own.
 */
final class Bamboo implements BlockKind {
    private static final double CHANCE = 1.0 / 3;
    private static final int MAX_HEIGHT = 16;

    @Override
    public boolean isEnabled(ServerConfig config) {
        return config.catchUpBamboo;
    }

    @Override
    public boolean covers(Block block) {
        return block instanceof BambooStalkBlock || block instanceof BambooSaplingBlock;
    }

    @Override
    public void catchUp(Window window, BlockPos pos, BlockState state) {
        ServerLevel level = window.level();
        if (!SugarCane.isOpen(level, pos.above())) {
            return;
        }
        RandomTicks.run(new Shoot(window, pos), window.draws(), window.growthRate(pos), window.generator());
    }

    /** The growing top of one bamboo plant, followed up as it grows. */
    private static final class Shoot implements GrowthSteps {
        private final Window window;
        private final ServerLevel level;
        private BlockPos top;

        Shoot(Window window, BlockPos top) {
            this.window = window;
            this.level = window.level();
            this.top = top;
        }

        @Override
        public double stepChance() {
            BlockState state = level.getBlockState(top);
            BlockPos above = top.above();
            if (!SugarCane.isOpen(level, above) || level.getRawBrightness(above, 0) < RandomTicks.GROWING_LIGHT) {
                return 0;
            }
            if (state.getBlock() instanceof BambooSaplingBlock) {
                return CHANCE;
            }
            if (state.getBlock() instanceof BambooStalkBlock && state.getValue(BambooStalkBlock.STAGE) == 0
                    && height(state) < MAX_HEIGHT) {
                return CHANCE;
            }
            return 0;
        }

        @Override
        public boolean step() {
            BlockState state = level.getBlockState(top);
            if (state.getBlock() instanceof BambooSaplingBlock) {
                ((BambooSaplingBlockAccessor) state.getBlock()).vanillaPlus$growBamboo(level, top);
            } else {
                ((BambooStalkBlockAccessor) state.getBlock()).vanillaPlus$growBamboo(state, level, top, window.random(), height(state));
            }
            top = top.above();
            return stepChance() > 0;
        }

        /** The stalk's height counting the top, as vanilla's growth step is given it. */
        private int height(BlockState stalk) {
            return ((BambooStalkBlockAccessor) stalk.getBlock()).vanillaPlus$heightBelow(level, top) + 1;
        }
    }
}
