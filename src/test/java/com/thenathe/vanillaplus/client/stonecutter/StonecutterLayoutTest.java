package com.thenathe.vanillaplus.client.stonecutter;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class StonecutterLayoutTest {
    @Test
    void fourColumnsIsVanillasWidth() {
        assertEquals(StonecutterLayout.VANILLA_WIDTH, StonecutterLayout.imageWidth(4));
        assertEquals(0, StonecutterLayout.extraWidth(4));
    }

    @Test
    void eachColumnAddsSixteenPixels() {
        assertEquals(176 + 3 * 16, StonecutterLayout.imageWidth(7));
        assertEquals(48, StonecutterLayout.extraWidth(7));
    }

    @Test
    void narrowScreensKeepVanillasFourColumns() {
        assertEquals(4, StonecutterLayout.columns(176));
        assertEquals(4, StonecutterLayout.columns(100));
    }

    @Test
    void widerScreensGetMoreColumnsUpToTheLimit() {
        // 8 pixels each side and 112 fixed leave 16 per column.
        assertEquals(5, StonecutterLayout.columns(16 + 112 + 5 * 16));
        assertEquals(5, StonecutterLayout.columns(16 + 112 + 6 * 16 - 1));
        assertEquals(StonecutterLayout.MAX_COLUMNS, StonecutterLayout.columns(2000));
    }
}
