package com.thenathe.vanillaplus.mobs;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.thenathe.vanillaplus.config.ServerConfig;
import net.minecraft.world.Difficulty;
import org.junit.jupiter.api.Test;

class MobScalingTest {
    final ServerConfig config = new ServerConfig();

    MobScalingTest() {
        // Growing difficulty starts off; these tests are about how it grows once switched on.
        config.mobScaling = true;
    }

    @Test
    void nothingChangesNearTheSpawnOnNormal() {
        MobScaling.Factor factor = MobScaling.compute(300, -20, 0, 1, config);
        assertEquals(0, factor.bonus());
        assertEquals(1, factor.total());
        assertEquals(config.eliteChance, factor.chance(config.eliteChance), 1e-9);
        assertEquals(config.eliteHealthMultiplier, factor.multiplier(config.eliteHealthMultiplier), 1e-9);
    }

    @Test
    void distanceCountsFromWhereItStarts() {
        // 2,000 blocks beyond the 500-block start is two steps of 20%.
        MobScaling.Factor factor = MobScaling.compute(2500, 0, 0, 1, config);
        assertEquals(0.4, factor.distanceBonus(), 1e-9);
        assertEquals(1.4, factor.total(), 1e-9);
    }

    @Test
    void eachPartStopsAtItsCap() {
        MobScaling.Factor factor = MobScaling.compute(1_000_000, 10_000, 1_000_000, 1, config);
        assertEquals(config.mobScalingDistanceCap, factor.distanceBonus(), 1e-9);
        assertEquals(config.mobScalingDepthCap, factor.depthBonus(), 1e-9);
        assertEquals(config.mobScalingAgeCap, factor.ageBonus(), 1e-9);
    }

    @Test
    void depthAndAgeGrowInSteps() {
        MobScaling.Factor factor = MobScaling.compute(0, 32, 150, 1, config);
        assertEquals(2 * config.mobScalingDepthBonus, factor.depthBonus(), 1e-9);
        assertEquals(1.5 * config.mobScalingAgeBonus, factor.ageBonus(), 1e-9);
    }

    @Test
    void switchedOffScalingLeavesOnlyTheDifficulty() {
        config.mobScaling = false;
        MobScaling.Factor factor = MobScaling.compute(1_000_000, 100, 1000, MobScaling.weight(Difficulty.HARD), config);
        assertEquals(1, factor.total());
        assertEquals(1.5 * config.eliteChance, factor.chance(config.eliteChance), 1e-9);
    }

    @Test
    void difficultyWeighsEveryChance() {
        assertEquals(0, MobScaling.weight(Difficulty.PEACEFUL));
        assertEquals(0, MobScaling.compute(5000, 0, 0, MobScaling.weight(Difficulty.PEACEFUL), config).chance(0.5));
        MobScaling.Factor easy = MobScaling.compute(0, 0, 0, MobScaling.weight(Difficulty.EASY), config);
        assertEquals(0.05, easy.chance(0.1), 1e-9);
        assertEquals(1.5, easy.multiplier(2), 1e-9);
    }

    @Test
    void chancesNeverPassCertainty() {
        MobScaling.Factor far = MobScaling.compute(1_000_000, 1000, 1_000_000, MobScaling.weight(Difficulty.HARD), config);
        assertEquals(1, far.chance(0.9));
    }
}
