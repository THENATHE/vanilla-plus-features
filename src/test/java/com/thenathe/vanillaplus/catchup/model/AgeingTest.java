package com.thenathe.vanillaplus.catchup.model;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class AgeingTest {
    @Test
    void aBabyGrowsOneTickAtATime() {
        assertEquals(-23_000, Ageing.after(-24_000, false, 1_000));
        assertEquals(0, Ageing.after(-24_000, false, 72_000), "grown up, and no further");
    }

    @Test
    void aLockedBabyStaysAsItIs() {
        assertEquals(-24_000, Ageing.after(-24_000, true, 72_000));
    }

    @Test
    void aBreedingCooldownRunsDown() {
        assertEquals(5_000, Ageing.after(6_000, false, 1_000));
        assertEquals(0, Ageing.after(6_000, false, 72_000));
        assertEquals(0, Ageing.after(6_000, true, 72_000), "a lock only holds a baby's age");
    }

    @Test
    void aGrownAnimalWithNoCooldownStaysAtZero() {
        assertEquals(0, Ageing.after(0, false, 72_000));
    }
}
