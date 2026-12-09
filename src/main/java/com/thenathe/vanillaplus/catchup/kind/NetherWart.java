package com.thenathe.vanillaplus.catchup.kind;

import com.thenathe.vanillaplus.catchup.Window;
import com.thenathe.vanillaplus.config.ServerConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Nether wart: one age in ten random ticks, needing no light. */
final class NetherWart extends StagedPlant {
    private static final double CHANCE = 1.0 / 10;

    @Override
    public boolean isEnabled(ServerConfig config) {
        return config.catchUpNetherWart;
    }

    @Override
    public boolean covers(Block block) {
        return block instanceof NetherWartBlock;
    }

    @Override
    public void catchUp(Window window, BlockPos pos, BlockState state) {
        int age = state.getValue(NetherWartBlock.AGE);
        int grown = grownAge(window, pos, age, NetherWartBlock.MAX_AGE, CHANCE);
        if (grown > age) {
            window.level().setBlock(pos, state.setValue(NetherWartBlock.AGE, grown), Block.UPDATE_CLIENTS);
        }
    }
}
