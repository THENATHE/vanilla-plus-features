package com.thenathe.vanillaplus.catchup.kind;

import com.thenathe.vanillaplus.catchup.model.Grazing;
import com.thenathe.vanillaplus.config.ServerConfig;
import java.util.random.RandomGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;

/**
 * Sheep eating while away: a sheared sheep with grass within reach grows its wool back, and a lamb's meals help it
 * grow up, on the timing of vanilla's eat-grass goal (see {@link Grazing}). A sheep left alone wanders to the grass
 * around it, so it may graze a couple of blocks from where it stands; with mob griefing on, one patch of grass is
 * eaten, however many meals there were.
 */
final class SheepGrazing implements MobKind {
    private static final int SECONDS_PER_LAMB_MEAL = Grazing.AGE_PER_LAMB_MEAL / 20;
    /** How far from where it stands a sheep finds grass, in blocks. */
    private static final int REACH = 2;

    @Override
    public boolean isEnabled(ServerConfig config) {
        return config.catchUpSheepGrazing;
    }

    @Override
    public boolean covers(AgeableMob mob) {
        return mob instanceof Sheep;
    }

    @Override
    public void catchUp(AgeableMob mob, long elapsed, ServerConfig config, RandomGenerator random) {
        Sheep sheep = (Sheep) mob;
        if (!sheep.isSheared() && !sheep.isBaby() || !(sheep.level() instanceof ServerLevel level)) {
            return;
        }
        BlockPos patch = findGrass(level, sheep.blockPosition());
        if (patch == null) {
            return;
        }
        boolean ageLocked = sheep.isAgeLocked();
        Grazing.Meals meals = Grazing.meals(sheep.getAge(), config.catchUpBabies && !ageLocked, !ageLocked, elapsed, random);
        if (!meals.any()) {
            return;
        }
        if (level.getGameRules().get(GameRules.MOB_GRIEFING)) {
            if (level.getBlockState(patch).is(BlockTags.EDIBLE_FOR_SHEEP)) {
                level.destroyBlock(patch, false);
            } else {
                level.setBlock(patch.below(), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        sheep.setSheared(false);
        if (meals.lambMeals() > 0 && sheep.canAgeUp()) {
            sheep.ageUp(SECONDS_PER_LAMB_MEAL * meals.lambMeals());
        }
    }

    /**
     * The nearest place at the sheep's feet level where vanilla's goal would let it eat: a plant sheep eat, or a grass
     * block under open footing. Null when there is none within reach.
     */
    private static BlockPos findGrass(ServerLevel level, BlockPos feet) {
        for (int distance = 0; distance <= REACH; distance++) {
            for (int dx = -distance; dx <= distance; dx++) {
                for (int dz = -distance; dz <= distance; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != distance) {
                        continue;
                    }
                    BlockPos place = feet.offset(dx, 0, dz);
                    BlockState state = level.getBlockState(place);
                    if (state.is(BlockTags.EDIBLE_FOR_SHEEP)
                            || state.getCollisionShape(level, place).isEmpty() && level.getBlockState(place.below()).is(Blocks.GRASS_BLOCK)) {
                        return place;
                    }
                }
            }
        }
        return null;
    }
}
