package com.thenathe.vanillaplus.catchup;

/**
 * The time catch-up may spend in one server tick. Work stops at the deadline wherever it can be broken off; the
 * few steps that can't (a tree growing is one call into the game) are limited to one a tick, and start only while
 * time is left, so a tick goes over by at most one of them.
 */
final class Budget {
    private final long deadline;
    private boolean heavyStepTaken;

    Budget(long start, long nanos) {
        this.deadline = start + nanos;
    }

    boolean isSpent() {
        return System.nanoTime() >= deadline;
    }

    boolean allowsHeavyStep() {
        return !heavyStepTaken && !isSpent();
    }

    void tookHeavyStep() {
        heavyStepTaken = true;
    }
}
