package com.thenathe.vanillaplus.catchup;

/**
 * An animal's own stamp: when it last ticked, on the catch-up clock. Animals wander between chunks, so each keeps
 * its own rather than borrowing its chunk's; one that walked out of a ticking chunk into a paused one isn't aged for
 * time it spent ticking. Saved with the animal, minus any time still owed to it (see {@link ChunkStamp}).
 */
public interface CatchUpMob {
    long NO_STAMP = Long.MIN_VALUE;
    String SAVE_KEY = "vanilla_plus_features:catch_up_clock";

    long vanillaPlus$lastTicked();

    void vanillaPlus$setLastTicked(long clock);

    /** Missed ticks waiting in the queue to be caught up. */
    long vanillaPlus$owed();

    void vanillaPlus$setOwed(long ticks);
}
