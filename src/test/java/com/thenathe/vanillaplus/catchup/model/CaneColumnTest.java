package com.thenathe.vanillaplus.catchup.model;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.thenathe.vanillaplus.catchup.RandomTicks;
import com.thenathe.vanillaplus.catchup.SameDistribution;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class CaneColumnTest {
    static final int RANDOM_TICK_SPEED = 3;

    @Test
    void matchesVanillaTickByTick() {
        long ticks = 2 * 24_000;
        SplittableRandom modelRandom = new SplittableRandom(11);
        SplittableRandom bruteRandom = new SplittableRandom(12);
        SameDistribution.assertSame(2_000, () -> {
            CaneColumn column = new CaneColumn(0, 1, 2);
            RandomTicks.run(column, RandomTicks.draws(ticks, RANDOM_TICK_SPEED), 1, modelRandom);
            return column.grown() * 16 + column.age();
        }, () -> {
            // Only the top block acts; random ticks on the rest of the column do nothing.
            int age = 0;
            int height = 1;
            for (long tick = 0; tick < ticks; tick++) {
                for (int pick = 0; pick < RANDOM_TICK_SPEED; pick++) {
                    if (bruteRandom.nextInt(RandomTicks.BLOCKS_PER_SECTION) != 0 || height >= 3) {
                        continue;
                    }
                    if (age == 15) {
                        height++;
                        age = 0;
                    } else {
                        age++;
                    }
                }
            }
            return (height - 1) * 16 + age;
        });
    }

    @Test
    void neverGrowsIntoABlock() {
        // Public report (sugar cane growing through and deleting blocks): a block right above stops the column.
        CaneColumn covered = new CaneColumn(15, 1, 0);
        assertEquals(0, RandomTicks.run(covered, Long.MAX_VALUE / 2, 1, new SplittableRandom(13)));
        assertEquals(0, covered.grown());

        CaneColumn oneFree = new CaneColumn(0, 1, 1);
        RandomTicks.run(oneFree, Long.MAX_VALUE / 2, 1, new SplittableRandom(14));
        assertEquals(1, oneFree.grown(), "grows into the one free block and stops under the next");
    }

    @Test
    void stopsAtThreeHigh() {
        CaneColumn column = new CaneColumn(0, 1, 10);
        RandomTicks.run(column, Long.MAX_VALUE / 2, 1, new SplittableRandom(15));
        assertEquals(2, column.grown());
        CaneColumn full = new CaneColumn(4, 3, 10);
        assertEquals(0, RandomTicks.run(full, Long.MAX_VALUE / 2, 1, new SplittableRandom(16)));
        assertEquals(4, full.age(), "a full column's top doesn't age, as in vanilla");
    }
}
