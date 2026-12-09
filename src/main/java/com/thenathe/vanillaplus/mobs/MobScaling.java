package com.thenathe.vanillaplus.mobs;

import com.thenathe.vanillaplus.config.ServerConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.storage.LevelData;

/**
 * How much harder mobs are at a place: one factor made of three parts (distance from world spawn, depth below sea
 * level and the world's age), each with its own strength and cap, and the game's difficulty as a weight on top.
 *
 * <p>The factor feeds the chances and bonuses of every harder-mobs feature. With difficulty scaling switched off the
 * parts are zero and the factor is 1, so the other features still follow the difficulty weight alone.
 */
public final class MobScaling {
    /** Blocks per step of the distance bonus. */
    static final double DISTANCE_STEP = 1000;
    /** Blocks below sea level per step of the depth bonus. */
    static final double DEPTH_STEP = 16;
    /** In-game days per step of the age bonus. */
    static final double AGE_STEP_DAYS = 100;
    static final long TICKS_PER_DAY = 24000;

    private MobScaling() {
    }

    /** What the factor is made of at one place, before and after the difficulty weight. */
    public record Factor(double distance, double distanceBonus, double depth, double depthBonus, double days,
                         double ageBonus, double weight) {
        public static final Factor NONE = new Factor(0, 0, 0, 0, 0, 0, 0);

        /** The three parts together, before the difficulty weight. */
        public double bonus() {
            return distanceBonus + depthBonus + ageBonus;
        }

        /** 1 near the world spawn; grows with each part, faster on Hard and slower on Easy. */
        public double total() {
            return 1 + weight * bonus();
        }

        /** A feature's chance at this place: weighted by difficulty and by the factor, never above 1. */
        public double chance(double base) {
            return Math.clamp(base * weight * total(), 0, 1);
        }

        /** A multiplier such as an elite's health: its bonus part is weighted by difficulty and by the factor. */
        public double multiplier(double base) {
            return 1 + (base - 1) * weight * total();
        }
    }

    /**
     * How strongly the game's difficulty scales every harder-mobs feature. Peaceful has no hostile mobs at all, Easy
     * halves every chance and bonus, Hard adds half again.
     */
    public static double weight(Difficulty difficulty) {
        return switch (difficulty) {
            case PEACEFUL -> 0;
            case EASY -> 0.5;
            case NORMAL -> 1;
            case HARD -> 1.5;
        };
    }

    /** The factor from measured distances, depth and age, following the settings. */
    public static Factor compute(double distance, double depth, double days, double weight, ServerConfig config) {
        if (!config.mobScaling) {
            return new Factor(distance, 0, depth, 0, days, 0, weight);
        }
        double beyondStart = Math.max(0, distance - config.mobScalingDistanceStart);
        double distanceBonus = Math.min(config.mobScalingDistanceCap, beyondStart / DISTANCE_STEP * config.mobScalingDistanceBonus);
        double depthBonus = Math.min(config.mobScalingDepthCap, Math.max(0, depth) / DEPTH_STEP * config.mobScalingDepthBonus);
        double ageBonus = Math.min(config.mobScalingAgeCap, Math.max(0, days) / AGE_STEP_DAYS * config.mobScalingAgeBonus);
        return new Factor(distance, distanceBonus, depth, depthBonus, days, ageBonus, weight);
    }

    /**
     * The factor at a place in a level. Distance is measured in Overworld blocks, so a Nether block counts eight, from
     * the world spawn. Depth counts only in dimensions with a sky; age is the world's total game time.
     */
    public static Factor at(ServerLevel level, BlockPos pos) {
        LevelData.RespawnData spawn = level.getRespawnData();
        ServerLevel spawnLevel = level.getServer().getLevel(spawn.dimension());
        double spawnScale = spawnLevel == null ? 1 : spawnLevel.dimensionType().coordinateScale();
        double scale = level.dimensionType().coordinateScale();
        double dx = pos.getX() * scale - spawn.pos().getX() * spawnScale;
        double dz = pos.getZ() * scale - spawn.pos().getZ() * spawnScale;
        double distance = Math.sqrt(dx * dx + dz * dz);
        double depth = level.dimensionType().hasSkyLight() ? level.getSeaLevel() - pos.getY() : 0;
        double days = level.getGameTime() / (double) TICKS_PER_DAY;
        return compute(distance, depth, days, weight(level.getDifficulty()), ServerConfig.get());
    }
}
