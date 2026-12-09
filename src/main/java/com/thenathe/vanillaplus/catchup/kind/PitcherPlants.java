package com.thenathe.vanillaplus.catchup.kind;

import com.thenathe.vanillaplus.catchup.RandomTicks;
import com.thenathe.vanillaplus.catchup.Window;
import com.thenathe.vanillaplus.config.ServerConfig;
import com.thenathe.vanillaplus.mixin.catchup.CropBlockAccessor;
import com.thenathe.vanillaplus.mixin.catchup.PitcherCropBlockAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.PitcherCropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * Pitcher pods, on the crop chance. Vanilla's own growth step does the growing, so the upper half appears the same
 * way; the step needs light of 8 and, from age 3 on, room above.
 */
final class PitcherPlants extends StagedPlant {
    private static final int PITCHER_LIGHT = 8;
    /** From this age the plant is two blocks tall. */
    private static final int FIRST_TALL_AGE = 3;

    @Override
    public boolean isEnabled(ServerConfig config) {
        return config.catchUpCrops;
    }

    @Override
    public boolean covers(Block block) {
        return block instanceof PitcherCropBlock;
    }

    @Override
    public void catchUp(Window window, BlockPos pos, BlockState state) {
        ServerLevel level = window.level();
        if (state.getValue(DoublePlantBlock.HALF) != DoubleBlockHalf.LOWER
                || level.getRawBrightness(pos, 0) < PITCHER_LIGHT) {
            return;
        }
        BlockPos above = pos.above();
        BlockState aboveState = level.getBlockState(above);
        boolean roomAbove = level.isInsideBuildHeight(above) && (aboveState.isAir() || aboveState.is(Blocks.PITCHER_CROP));
        int maxAge = roomAbove ? PitcherCropBlock.MAX_AGE : FIRST_TALL_AGE - 1;
        double chance = RandomTicks.cropChance(CropBlockAccessor.vanillaPlus$growthSpeed(state.getBlock(), level, pos));
        int age = state.getValue(PitcherCropBlock.AGE);
        int grown = grownAge(window, pos, age, maxAge, chance);
        if (grown > age) {
            ((PitcherCropBlockAccessor) state.getBlock()).vanillaPlus$grow(level, state, pos, grown - age);
        }
    }
}
