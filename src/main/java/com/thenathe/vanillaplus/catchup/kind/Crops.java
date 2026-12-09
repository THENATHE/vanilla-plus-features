package com.thenathe.vanillaplus.catchup.kind;

import com.thenathe.vanillaplus.catchup.RandomTicks;
import com.thenathe.vanillaplus.catchup.Window;
import com.thenathe.vanillaplus.config.ServerConfig;
import com.thenathe.vanillaplus.mixin.catchup.CropBlockAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.BeetrootBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.TorchflowerCropBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Wheat, carrots, potatoes, beetroot and torchflower seeds: vanilla's crop rule, with the growth speed from the
 * farmland, water and neighbours the crop has when it catches up, and the light it has then.
 */
final class Crops extends StagedPlant {
    /** Beetroot and torchflower ignore a third of their random ticks before the crop rule. */
    private static final double SLOW_CROP_SHARE = 2.0 / 3.0;

    @Override
    public boolean isEnabled(ServerConfig config) {
        return config.catchUpCrops;
    }

    @Override
    public boolean covers(Block block) {
        return block instanceof CropBlock;
    }

    @Override
    public void catchUp(Window window, BlockPos pos, BlockState state) {
        ServerLevel level = window.level();
        CropBlock crop = (CropBlock) state.getBlock();
        if (level.getRawBrightness(pos, 0) < RandomTicks.GROWING_LIGHT) {
            return;
        }
        double chance = RandomTicks.cropChance(CropBlockAccessor.vanillaPlus$growthSpeed(crop, level, pos));
        if (crop instanceof BeetrootBlock || crop instanceof TorchflowerCropBlock) {
            chance *= SLOW_CROP_SHARE;
        }
        int age = crop.getAge(state);
        int grown = grownAge(window, pos, age, crop.getMaxAge(), chance);
        if (grown > age) {
            level.setBlock(pos, crop.getStateForAge(grown), Block.UPDATE_CLIENTS);
        }
    }
}
