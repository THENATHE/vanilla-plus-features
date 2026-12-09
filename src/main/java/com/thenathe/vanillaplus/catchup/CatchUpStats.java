package com.thenathe.vanillaplus.catchup;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/** What catch-up has cost lately, for operators checking it stays within its budget. */
final class CatchUpStats {
    /** Ten seconds of ticks. */
    static final int RECENT_TICKS = 200;

    private final long[] recentNanos = new long[RECENT_TICKS];
    private int nextSlot;
    private int filled;
    private long chunksDone;
    private long mobsDone;
    private long longestStepNanos;
    private String longestStep = "";
    private long totalNanos;
    /** For each kind of step (a block type, a mob type): how many, their total time and the longest, in nanoseconds. */
    private final Map<Object, long[]> steps = new HashMap<>();

    void reset() {
        Arrays.fill(recentNanos, 0);
        nextSlot = 0;
        filled = 0;
        chunksDone = 0;
        mobsDone = 0;
        longestStepNanos = 0;
        longestStep = "";
        totalNanos = 0;
        steps.clear();
    }

    /** One indivisible piece of work (a block, a furnace, an animal), which the budget can't cut short. */
    void stepTook(long nanos, Object what) {
        long[] kind = steps.computeIfAbsent(what, key -> new long[3]);
        kind[0]++;
        kind[1] += nanos;
        kind[2] = Math.max(kind[2], nanos);
        if (nanos > longestStepNanos) {
            longestStepNanos = nanos;
            longestStep = what.toString();
        }
    }

    double longestStepMillis() {
        return longestStepNanos / 1_000_000.0;
    }

    String longestStep() {
        return longestStep;
    }

    void tickSpent(long nanos) {
        totalNanos += nanos;
        recentNanos[nextSlot] = nanos;
        nextSlot = (nextSlot + 1) % RECENT_TICKS;
        filled = Math.min(RECENT_TICKS, filled + 1);
    }

    void chunkDone() {
        chunksDone++;
    }

    void mobDone() {
        mobsDone++;
    }

    /** The average over the recent ticks that did any catching up. */
    double averageMillis() {
        long total = 0;
        for (int i = 0; i < filled; i++) {
            total += recentNanos[i];
        }
        return filled == 0 ? 0 : total / (double) filled / 1_000_000;
    }

    double mostMillis() {
        long most = 0;
        for (int i = 0; i < filled; i++) {
            most = Math.max(most, recentNanos[i]);
        }
        return most / 1_000_000.0;
    }

    /** All the time spent since the server started, for measuring it tick by tick from outside. */
    long totalNanos() {
        return totalNanos;
    }

    /** A copy of the time taken by each kind of step: count, total and longest, in nanoseconds. */
    Map<String, long[]> steps() {
        Map<String, long[]> copy = new HashMap<>();
        steps.forEach((what, kind) -> copy.put(what.toString(), kind.clone()));
        return copy;
    }

    int ticksMeasured() {
        return filled;
    }

    long chunksDone() {
        return chunksDone;
    }

    long mobsDone() {
        return mobsDone;
    }
}
