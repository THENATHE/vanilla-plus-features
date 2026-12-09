package com.thenathe.vanillaplus.villagerinventory;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class BreedingReadinessTest {
    @Test
    void twelvePointsOfFoodAreEnough() {
        assertEquals(BreedingReadiness.NEEDS_FOOD, BreedingReadiness.of(11, 0, false));
        assertEquals(BreedingReadiness.READY, BreedingReadiness.of(12, 0, false));
        assertEquals(BreedingReadiness.READY, BreedingReadiness.of(40, 0, false));
    }

    @Test
    void babiesAreTooYoungWhateverTheyCarry() {
        assertEquals(BreedingReadiness.TOO_YOUNG, BreedingReadiness.of(40, -24000, false));
        assertEquals(BreedingReadiness.TOO_YOUNG, BreedingReadiness.of(0, -1, false));
    }

    @Test
    void foodComesBeforeTheRestAfterBreeding() {
        assertEquals(BreedingReadiness.NEEDS_FOOD, BreedingReadiness.of(4, 6000, false));
        assertEquals(BreedingReadiness.RESTING, BreedingReadiness.of(12, 6000, false));
    }

    @Test
    void sleepingVillagersAreReadyOnceAwake() {
        assertEquals(BreedingReadiness.READY_WHEN_AWAKE, BreedingReadiness.of(12, 0, true));
        assertEquals(BreedingReadiness.NEEDS_FOOD, BreedingReadiness.of(8, 0, true));
    }
}
