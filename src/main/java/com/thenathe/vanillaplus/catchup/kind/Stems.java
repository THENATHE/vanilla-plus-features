package com.thenathe.vanillaplus.catchup.kind;

import com.thenathe.vanillaplus.catchup.RandomTicks;
import com.thenathe.vanillaplus.catchup.Window;
import com.thenathe.vanillaplus.catchup.model.StemGrowth;
import com.thenathe.vanillaplus.config.ServerConfig;
import com.thenathe.vanillaplus.mixin.catchup.CropBlockAccessor;
import com.thenathe.vanillaplus.mixin.catchup.StemBlockAccessor;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Melon and pumpkin stems: they age on the crop rule, then put one fruit on a free side where it has something to
 * sit on, and turn into the attached stem, as vanilla does.
 */
final class Stems implements BlockKind {
    @Override
    public boolean isEnabled(ServerConfig config) {
        return config.catchUpStems;
    }

    @Override
    public boolean covers(Block block) {
        return block instanceof StemBlock;
    }

    @Override
    public void catchUp(Window window, BlockPos pos, BlockState state) {
        ServerLevel level = window.level();
        if (level.getRawBrightness(pos, 0) < RandomTicks.GROWING_LIGHT) {
            return;
        }
        StemBlockAccessor stem = (StemBlockAccessor) state.getBlock();
        List<Direction> freeSides = new ArrayList<>();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos fruitPos = pos.relative(side);
            if (level.getBlockState(fruitPos).isAir() && level.getBlockState(fruitPos.below()).is(stem.vanillaPlus$fruitSupportBlocks())) {
                freeSides.add(side);
            }
        }
        double chance = RandomTicks.cropChance(CropBlockAccessor.vanillaPlus$growthSpeed(state.getBlock(), level, pos));
        int age = state.getValue(StemBlock.AGE);
        StemGrowth growth = new StemGrowth(age, chance, freeSides.size(), window.generator());
        RandomTicks.run(growth, window.draws(), window.growthRate(pos), window.generator());
        if (growth.fruitSide() >= 0 && bearFruit(level, pos, stem, freeSides.get(growth.fruitSide()))) {
            return;
        }
        if (growth.age() > age) {
            level.setBlock(pos, state.setValue(StemBlock.AGE, growth.age()), Block.UPDATE_CLIENTS);
        }
    }

    private static boolean bearFruit(ServerLevel level, BlockPos pos, StemBlockAccessor stem, Direction side) {
        Registry<Block> blocks = level.registryAccess().lookupOrThrow(Registries.BLOCK);
        Optional<Block> fruit = blocks.getOptional(stem.vanillaPlus$fruit());
        Optional<Block> attachedStem = blocks.getOptional(stem.vanillaPlus$attachedStem());
        if (fruit.isEmpty() || attachedStem.isEmpty()) {
            return false;
        }
        level.setBlockAndUpdate(pos.relative(side), fruit.get().defaultBlockState());
        level.setBlockAndUpdate(pos, attachedStem.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, side));
        return true;
    }
}
