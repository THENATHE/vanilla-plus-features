package com.thenathe.vanillaplus.catchup;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.thenathe.vanillaplus.catchup.model.StagedGrowth;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class RandomTicksTest {
    static final int RANDOM_TICK_SPEED = 3;

    @Test
    void drawsAreTicksTimesTheRandomTickSpeed() {
        assertEquals(72_000, RandomTicks.draws(24_000, 3));
        assertEquals(0, RandomTicks.draws(24_000, 0));
        assertEquals(0, RandomTicks.draws(-5, 3));
    }

    @Test
    void aChanceOfNothingNeverSucceedsAndCertaintyAlwaysDoes() {
        SplittableRandom random = new SplittableRandom(1);
        assertEquals(Long.MAX_VALUE, RandomTicks.drawsUntilSuccess(0, random));
        assertEquals(Long.MAX_VALUE, RandomTicks.drawsUntilSuccess(Double.NaN, random));
        assertEquals(1, RandomTicks.drawsUntilSuccess(1, random));
        assertEquals(1, RandomTicks.drawsUntilSuccess(3, random));
    }

    @Test
    void waitsAverageOneOverTheChance() {
        SplittableRandom random = new SplittableRandom(2);
        double chance = 1.0 / 26 / RandomTicks.BLOCKS_PER_SECTION;
        double total = 0;
        int samples = 200_000;
        for (int i = 0; i < samples; i++) {
            total += RandomTicks.drawsUntilSuccess(chance, random);
        }
        double mean = total / samples;
        assertEquals(1 / chance, mean, 0.01 / chance);
    }

    @Test
    void cropChanceMatchesVanillasRoll() {
        assertEquals(1.0 / 26, RandomTicks.cropChance(1.0F));
        assertEquals(1.0 / 3, RandomTicks.cropChance(10.0F));
        assertEquals(1.0 / 13, RandomTicks.cropChance(2.0F));
    }

    @Test
    void aRateOfZeroStopsGrowth() {
        StagedGrowth crop = new StagedGrowth(0, 7, 1.0 / 3);
        assertEquals(0, RandomTicks.run(crop, 1_000_000, 0, new SplittableRandom(3)));
        assertEquals(0, crop.age());
    }

    @Test
    void stagedGrowthMatchesTickByTickRandomTicks() {
        long ticks = 12_000;
        double chance = 1.0 / 3;
        SplittableRandom modelRandom = new SplittableRandom(4);
        SplittableRandom bruteRandom = new SplittableRandom(5);
        SameDistribution.assertSame(2_000, () -> {
            StagedGrowth crop = new StagedGrowth(0, 7, chance);
            RandomTicks.run(crop, RandomTicks.draws(ticks, RANDOM_TICK_SPEED), 1, modelRandom);
            return crop.age();
        }, () -> {
            int age = 0;
            for (long tick = 0; tick < ticks; tick++) {
                for (int pick = 0; pick < RANDOM_TICK_SPEED; pick++) {
                    if (bruteRandom.nextInt(RandomTicks.BLOCKS_PER_SECTION) == 0 && age < 7 && bruteRandom.nextInt(3) == 0) {
                        age++;
                    }
                }
            }
            return age;
        });
    }

    @Test
    void aSeasonalRateScalesTheChance() {
        long ticks = 12_000;
        SplittableRandom modelRandom = new SplittableRandom(6);
        SplittableRandom halfRandom = new SplittableRandom(7);
        SameDistribution.assertSame(4_000, () -> {
            StagedGrowth crop = new StagedGrowth(0, 7, 1.0 / 3);
            RandomTicks.run(crop, RandomTicks.draws(ticks, RANDOM_TICK_SPEED), 0.5, modelRandom);
            return crop.age();
        }, () -> {
            StagedGrowth crop = new StagedGrowth(0, 7, 1.0 / 6);
            RandomTicks.run(crop, RandomTicks.draws(ticks, RANDOM_TICK_SPEED), 1, halfRandom);
            return crop.age();
        });
    }

    @Test
    void aFullyGrownPlantTakesNoSteps() {
        StagedGrowth crop = new StagedGrowth(7, 7, 1);
        assertEquals(0, RandomTicks.run(crop, 1_000_000, 1, new SplittableRandom(8)));
        assertTrue(crop.stepChance() == 0);
    }
}
