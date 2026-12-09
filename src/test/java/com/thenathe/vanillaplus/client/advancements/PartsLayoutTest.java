package com.thenathe.vanillaplus.client.advancements;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class PartsLayoutTest {
    @Test
    void aShortListIsOneColumn() {
        assertEquals(new PartsLayout(5, 1, 1), PartsLayout.of(5, 10, 4));
    }

    @Test
    void columnsAreBalanced() {
        // 36 parts in at most 20 rows: two columns of 18, not 20 and 16.
        assertEquals(new PartsLayout(18, 2, 1), PartsLayout.of(36, 20, 4));
    }

    @Test
    void aListTooLongForAllColumnsIsPaged() {
        PartsLayout layout = PartsLayout.of(100, 10, 3);
        assertEquals(new PartsLayout(10, 3, 4), layout);
        assertEquals(30, layout.perPage());
    }

    @Test
    void limitsBelowOneCountAsOne() {
        assertEquals(new PartsLayout(1, 3, 1), PartsLayout.of(3, 0, 5));
    }
}
