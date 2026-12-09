package com.thenathe.vanillaplus.client.advancements;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class RoomyAdvancementsTest {
    @Test
    void theInsideIsWhatsLeftAfterMarginsAndBorders() {
        assertEquals(400 - 64 - 18, RoomyAdvancements.insideSize(400, 64, 18, 234));
    }

    @Test
    void neverSmallerThanVanilla() {
        assertEquals(234, RoomyAdvancements.insideSize(200, 64, 18, 234));
    }
}
