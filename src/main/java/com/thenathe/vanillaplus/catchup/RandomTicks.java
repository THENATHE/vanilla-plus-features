package com.thenathe.vanillaplus.catchup;

import java.util.random.RandomGenerator;

/**
 * Vanilla's random ticks, worked out in closed form instead of replayed.
 *
 * <p>Every game tick, each chunk section with a randomly ticking block in it picks {@code randomTickSpeed}
 * positions out of its 4096, independently and with repeats, and ticks whatever is there. For one block each pick
 * is a trial that lands on it with chance 1/4096, so over {@code t} game ticks it sees {@code t × randomTickSpeed}
 * independent trials, called draws here. A plant that grows with chance {@code p} per random tick grows on any one
 * draw with chance {@code p / 4096}, and the number of draws until it does is geometric. Walking a plant through
 * its steps by drawing those waits gives exactly the distribution of a chunk that stayed loaded, at the cost of one
 * draw per step rather than one per missed tick.
 */
public final class RandomTicks {
    public static final int BLOCKS_PER_SECTION = 4096;
    /** The light most plants need on a random tick to grow. */
    public static final int GROWING_LIGHT = 9;
    /** More than any covered plant can take (a cactus column's ages); only a guard against a rule that never ends. */
    public static final int MOST_STEPS = 256;

    private RandomTicks() {
    }

    /** How many random-tick draws a section makes in {@code elapsedTicks} game ticks. */
    public static long draws(long elapsedTicks, int randomTickSpeed) {
        return Math.max(0, elapsedTicks) * Math.max(0, randomTickSpeed);
    }

    /**
     * The number of draws up to and including the first success, for a success chance per draw: geometric, by
     * inversion, so one uniform number decides it. Returns {@link Long#MAX_VALUE} when the chance is 0.
     */
    public static long drawsUntilSuccess(double chancePerDraw, RandomGenerator random) {
        if (!(chancePerDraw > 0)) {
            return Long.MAX_VALUE;
        }
        if (chancePerDraw >= 1) {
            return 1;
        }
        // 1 - nextDouble() lies in (0, 1], so the logarithm is finite.
        double trials = Math.ceil(Math.log(1.0 - random.nextDouble()) / Math.log1p(-chancePerDraw));
        if (trials >= Long.MAX_VALUE) {
            return Long.MAX_VALUE;
        }
        return Math.max(1, (long) trials);
    }

    /** {@link #drawsUntilSuccess} for a chance per random tick on the block, rather than per draw. */
    public static long drawsUntilGrowth(double chancePerRandomTick, RandomGenerator random) {
        return drawsUntilSuccess(chancePerRandomTick / BLOCKS_PER_SECTION, random);
    }

    /**
     * Grows a plant through as many steps as {@code draws} random-tick draws give it. Each wait starts where the
     * last step happened, so a step that changes the chance (a cactus that flowers, a column that moves up) changes
     * it for the rest of the time only. {@code rate} scales every step's chance, for a seasons mod's growth rate.
     * Returns the number of steps taken.
     */
    public static int run(GrowthSteps plant, long draws, double rate, RandomGenerator random) {
        long remaining = draws;
        int steps = 0;
        while (steps < MOST_STEPS) {
            long wait = drawsUntilGrowth(plant.stepChance() * rate, random);
            if (wait > remaining) {
                break;
            }
            remaining -= wait;
            steps++;
            if (!plant.step()) {
                break;
            }
        }
        return steps;
    }

    /** The chance per random tick that a crop on vanilla's growth speed rule gains an age: 1 in (25 / speed) + 1. */
    public static double cropChance(float growthSpeed) {
        return 1.0 / ((int) (25.0F / growthSpeed) + 1);
    }
}
