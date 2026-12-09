package com.thenathe.vanillaplus.mobs;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class GearTiersTest {
    @Test
    void unluckyRollsKeepTheStartingType() {
        assertEquals(2, GearTiers.roll(() -> 0.99, 2, 5, 1));
    }

    @Test
    void luckyRollsStopAtTheCeiling() {
        assertEquals(5, GearTiers.roll(() -> 0, 1, 5, 1));
        assertEquals(GearTiers.NETHERITE, GearTiers.roll(() -> 0, 0, GearTiers.NETHERITE, 1));
    }

    @Test
    void aLowCeilingWinsOverTheStart() {
        assertEquals(GearTiers.LEATHER, GearTiers.roll(() -> 0, 2, GearTiers.LEATHER, 3));
    }

    @Test
    void aBiggerFactorMakesStepsLikelier() {
        // 0.3 misses the plain 25% step chance but makes the 37.5% chance of a 1.5 factor.
        assertEquals(0, GearTiers.roll(() -> 0.3, 0, 5, 1));
        assertEquals(5, GearTiers.roll(() -> 0.3, 0, 5, 1.5));
    }
}
