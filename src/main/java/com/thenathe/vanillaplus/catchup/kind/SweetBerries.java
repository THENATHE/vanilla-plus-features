package com.thenathe.vanillaplus.catchup.kind;

import com.thenathe.vanillaplus.catchup.RandomTicks;
import com.thenathe.vanillaplus.catchup.Window;
import com.thenathe.vanillaplus.config.ServerConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;

/**
 * Sweet berry bushes: one age in five random ticks with light of 9 above the bush. Vanilla sends a block-change
 * vibration with each age; catch-up sends one for the whole change.
 */
final class SweetBerries extends StagedPlant {
    private static final double CHANCE = 1.0 / 5;

    @Override
    public boolean isEnabled(ServerConfig config) {
        return config.catchUpSweetBerries;
    }

    @Override
    public boolean covers(Block block) {
        return block instanceof SweetBerryBushBlock;
    }

    @Override
    public void catchUp(Window window, BlockPos pos, BlockState state) {
        ServerLevel level = window.level();
        if (level.getRawBrightness(pos.above(), 0) < RandomTicks.GROWING_LIGHT) {
            return;
        }
        int age = state.getValue(SweetBerryBushBlock.AGE);
        int grown = grownAge(window, pos, age, SweetBerryBushBlock.MAX_AGE, CHANCE);
        if (grown > age) {
            BlockState grownState = state.setValue(SweetBerryBushBlock.AGE, grown);
            level.setBlock(pos, grownState, Block.UPDATE_CLIENTS);
            level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(grownState));
        }
    }
}
