package com.thenathe.vanillaplus.trees;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

class DecayTimingTest {
    @Test
    void delaysCoverTheWholeWindowAndNothingElse() {
        Random random = new Random(1);
        Set<Integer> seen = new HashSet<>();
        for (int i = 0; i < 2000; i++) {
            int delay = DecayTiming.delay(2, 20, random::nextInt);
            assertTrue(delay >= 2 && delay <= 20, "delay " + delay);
            seen.add(delay);
        }
        assertEquals(19, seen.size());
    }

    @Test
    void theEndsOfTheWindowAreReachable() {
        assertEquals(2, DecayTiming.delay(2, 20, bound -> 0));
        assertEquals(20, DecayTiming.delay(2, 20, bound -> bound - 1));
    }

    @Test
    void aReversedWindowIsReadTheRightWayRound() {
        assertEquals(5, DecayTiming.delay(9, 5, bound -> 0));
        assertEquals(9, DecayTiming.delay(9, 5, bound -> bound - 1));
    }

    @Test
    void waitsAreAtLeastOneTick() {
        assertEquals(1, DecayTiming.delay(0, 0, bound -> 0));
        assertEquals(1, DecayTiming.delay(-4, 1, bound -> bound - 1));
    }

    @Test
    void decayIsDueFromItsTickOn() {
        assertFalse(DecayTiming.isDue(100, 99));
        assertTrue(DecayTiming.isDue(100, 100));
        assertTrue(DecayTiming.isDue(100, 140));
    }
}
