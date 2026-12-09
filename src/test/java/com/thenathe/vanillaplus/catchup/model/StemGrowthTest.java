package com.thenathe.vanillaplus.catchup.model;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.thenathe.vanillaplus.catchup.RandomTicks;
import com.thenathe.vanillaplus.catchup.SameDistribution;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class StemGrowthTest {
    static final int RANDOM_TICK_SPEED = 3;

    @Test
    void matchesVanillaTickByTick() {
        long ticks = 24_000;
        double chance = 1.0 / 3;
        int freeSides = 2;
        SplittableRandom modelRandom = new SplittableRandom(31);
        SplittableRandom bruteRandom = new SplittableRandom(32);
        SameDistribution.assertSame(2_000, () -> {
            StemGrowth stem = new StemGrowth(0, chance, freeSides, modelRandom);
            RandomTicks.run(stem, RandomTicks.draws(ticks, RANDOM_TICK_SPEED), 1, modelRandom);
            return stem.age() + (stem.fruitSide() + 1) * 8;
        }, () -> {
            int age = 0;
            int fruitSide = -1;
            for (long tick = 0; tick < ticks && fruitSide < 0; tick++) {
                for (int pick = 0; pick < RANDOM_TICK_SPEED && fruitSide < 0; pick++) {
                    if (bruteRandom.nextInt(RandomTicks.BLOCKS_PER_SECTION) != 0 || bruteRandom.nextInt(3) != 0) {
                        continue;
                    }
                    if (age < 7) {
                        age++;
                    } else {
                        // Vanilla picks one of four sides; the first two are the free ones here.
                        int side = bruteRandom.nextInt(4);
                        if (side < freeSides) {
                            fruitSide = side;
                        }
                    }
                }
            }
            return age + (fruitSide + 1) * 8;
        });
    }

    @Test
    void noRoomMeansNoFruit() {
        StemGrowth stem = new StemGrowth(7, 1, 0, new SplittableRandom(33));
        assertEquals(0, RandomTicks.run(stem, Long.MAX_VALUE / 2, 1, new SplittableRandom(34)));
        assertEquals(-1, stem.fruitSide());
    }
}
