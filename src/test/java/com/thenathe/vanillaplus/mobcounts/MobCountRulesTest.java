package com.thenathe.vanillaplus.mobcounts;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class MobCountRulesTest {
    static final long MINUTE = 60_000L;

    @Test
    void theCeilingIsOneCountPerSharingPlayer() {
        assertEquals(0, MobCounts.ceiling(70, 0));
        assertEquals(70, MobCounts.ceiling(70, 1));
        assertEquals(280, MobCounts.ceiling(70, 4));
        assertEquals(0, MobCounts.ceiling(0, 4), "a category switched off stays off");
    }

    @Test
    void playersGoAfkAfterTheSetTime() {
        long now = 100 * MINUTE;
        assertFalse(MobCounts.isAfk(now - 4 * MINUTE, now, 5 * MINUTE));
        assertTrue(MobCounts.isAfk(now - 5 * MINUTE, now, 5 * MINUTE));
        assertFalse(MobCounts.isAfk(0, now, 5 * MINUTE), "a player with no recorded action yet");
    }
}
