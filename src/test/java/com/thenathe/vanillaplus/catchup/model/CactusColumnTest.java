package com.thenathe.vanillaplus.catchup.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.thenathe.vanillaplus.catchup.RandomTicks;
import com.thenathe.vanillaplus.catchup.SameDistribution;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class CactusColumnTest {
    static final int RANDOM_TICK_SPEED = 3;
    static final boolean[] ALL = {true, true, true};

    @Test
    void matchesVanillaTickByTickWithFlowers() {
        long ticks = 2 * 24_000;
        SplittableRandom modelRandom = new SplittableRandom(21);
        SplittableRandom bruteRandom = new SplittableRandom(22);
        SameDistribution.assertSame(3_000, () -> {
            CactusColumn column = new CactusColumn(0, 1, ALL, ALL, modelRandom);
            RandomTicks.run(column, RandomTicks.draws(ticks, RANDOM_TICK_SPEED), 1, modelRandom);
            return outcome(column.grown(), column.flowered(), column.age());
        }, () -> bruteForce(ticks, bruteRandom));
    }

    /** Vanilla's cactus random tick on the top block, on open ground where every block could stand. */
    static int bruteForce(long ticks, SplittableRandom random) {
        int age = 0;
        int height = 1;
        boolean flowered = false;
        for (long tick = 0; tick < ticks; tick++) {
            for (int pick = 0; pick < RANDOM_TICK_SPEED; pick++) {
                if (random.nextInt(RandomTicks.BLOCKS_PER_SECTION) != 0 || flowered) {
                    continue;
                }
                if (height >= 3 && age == 15) {
                    continue;
                }
                if (age == 8) {
                    if (random.nextDouble() <= (height >= 3 ? 0.25 : 0.1)) {
                        flowered = true;
                    }
                } else if (age == 15 && height < 3) {
                    height++;
                    age = 0;
                    continue;
                }
                if (age < 15) {
                    age++;
                }
            }
        }
        return outcome(height - 1, flowered, age);
    }

    static int outcome(int grown, boolean flowered, int age) {
        return grown * 32 + (flowered ? 16 : 0) + age;
    }

    @Test
    void doesNotGrowBesideASolidBlock() {
        // Public report #20: a cactus grew with a block beside it. Here the next block can't stand, so the column
        // ages to 15 and stops; no block is grown to break off.
        boolean[] cannotStand = {false, false, false};
        CactusColumn column = new CactusColumn(0, 1, ALL, cannotStand, new SplittableRandom(23));
        RandomTicks.run(column, Long.MAX_VALUE / 2, 1, new SplittableRandom(24));
        assertEquals(0, column.grown());
        assertFalse(column.flowered(), "a flower needs the same footing");
        assertEquals(15, column.age());
    }

    @Test
    void stopsBelowABlock() {
        boolean[] blocked = {true, false, false};
        CactusColumn column = new CactusColumn(0, 1, blocked, ALL, new SplittableRandom(25));
        RandomTicks.run(column, Long.MAX_VALUE / 2, 1, new SplittableRandom(26));
        assertEquals(column.flowered() ? 0 : 1, column.grown(), "at most one block, into the one free space");
    }

    @Test
    void aFlowerStopsTheColumn() {
        // With a chance of 1 the flower always comes at age 8.
        CactusColumn column = new CactusColumn(8, 3, ALL, ALL, new FixedRandom(0.0));
        RandomTicks.run(column, Long.MAX_VALUE / 2, 1, new SplittableRandom(27));
        assertEquals(0, column.grown());
        assertEquals(true, column.flowered());
        assertEquals(9, column.age());
    }

    /** A random source whose doubles are all the same. */
    record FixedRandom(double value) implements java.util.random.RandomGenerator {
        @Override
        public long nextLong() {
            return 0;
        }

        @Override
        public double nextDouble() {
            return value;
        }
    }
}
