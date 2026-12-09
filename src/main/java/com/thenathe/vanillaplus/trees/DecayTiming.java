package com.thenathe.vanillaplus.trees;

import java.util.function.IntUnaryOperator;

/** When a cut-off leaf decays under fast leaf decay: a random wait inside the configured window. */
public final class DecayTiming {
    private DecayTiming() {
    }

    /**
     * A wait of {@code min} to {@code max} ticks, both included. A window given the wrong way round is read the
     * right way round, and every wait is at least one tick, since a block tick can't be scheduled sooner.
     *
     * @param random returns a number from 0 up to, but not including, its argument
     */
    public static int delay(int min, int max, IntUnaryOperator random) {
        int low = Math.max(1, Math.min(min, max));
        int high = Math.max(low, Math.max(min, max));
        return low + random.applyAsInt(high - low + 1);
    }

    /** Whether a decay scheduled for {@code due} may happen at {@code now}. */
    public static boolean isDue(long due, long now) {
        return now >= due;
    }
}
