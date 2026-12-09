package com.thenathe.vanillaplus.hoppers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ModuleLayoutTest {
    private static final int PULL = ModuleLayout.PULL_SLOT;
    private static final int FILTER = ModuleLayout.FILTER_SLOT;
    private static final int FILTER_ITEM = ModuleLayout.FILTER_ITEM_SLOT;
    private static final int NONE = ModuleLayout.NOT_A_MODULE;

    @Test
    void aHopperWithoutModulesHasNoRules() {
        for (int slot = 0; slot < ModuleLayout.SLOTS; slot++) {
            assertFalse(ModuleLayout.locked(ModuleLayout.NONE, slot));
            assertTrue(ModuleLayout.automationMayTake(ModuleLayout.NONE, slot, 64));
            assertTrue(ModuleLayout.automationMayInsert(ModuleLayout.NONE, slot, false, false));
            assertTrue(ModuleLayout.shiftClickTarget(ModuleLayout.NONE, NONE, slot));
            assertEquals(64, ModuleLayout.playerMaxStack(ModuleLayout.NONE, NONE, slot, 64));
        }
    }

    @Test
    void thePullModuleLocksOnlyItsOwnSlot() {
        byte layout = ModuleLayout.of(true, false);
        assertTrue(ModuleLayout.locked(layout, PULL));
        assertFalse(ModuleLayout.automationMayTake(layout, PULL, 1));
        assertFalse(ModuleLayout.automationMayInsert(layout, PULL, false, false));
        // Without a filter module, slots 4 and 5 stay ordinary.
        assertTrue(ModuleLayout.automationMayInsert(layout, FILTER, false, false));
        assertTrue(ModuleLayout.automationMayInsert(layout, FILTER_ITEM, false, false));
        assertTrue(ModuleLayout.automationMayTake(layout, FILTER_ITEM, 3));
    }

    @Test
    void theFilterLetsInOnlyMatchingItemsAndOnlyIntoWorkingSlots() {
        byte layout = ModuleLayout.of(false, true);
        assertTrue(ModuleLayout.automationMayInsert(layout, 0, true, true));
        assertTrue(ModuleLayout.automationMayInsert(layout, 1, true, true));
        // Without a pull module, slot 3 takes matching items too.
        assertTrue(ModuleLayout.automationMayInsert(layout, PULL, true, true));
        assertFalse(ModuleLayout.automationMayInsert(layout, 0, true, false));
        assertFalse(ModuleLayout.automationMayInsert(layout, FILTER, true, true));
        assertFalse(ModuleLayout.automationMayInsert(layout, FILTER_ITEM, true, true));
    }

    @Test
    void withBothModulesMatchingItemsUseSlotsOneAndTwoOnly() {
        byte layout = ModuleLayout.PULL_AND_FILTER;
        assertTrue(ModuleLayout.automationMayInsert(layout, 0, true, true));
        assertTrue(ModuleLayout.automationMayInsert(layout, 1, true, true));
        assertFalse(ModuleLayout.automationMayInsert(layout, PULL, true, true));
    }

    @Test
    void aFilterWithNoFilterItemAcceptsNothing() {
        byte layout = ModuleLayout.of(false, true);
        for (int slot = 0; slot < ModuleLayout.SLOTS; slot++) {
            assertFalse(ModuleLayout.automationMayInsert(layout, slot, false, false));
        }
        // A player may still set the filter item by hand, one at a time.
        assertTrue(ModuleLayout.playerMayPlace(NONE, FILTER_ITEM));
        assertEquals(1, ModuleLayout.playerMaxStack(layout, NONE, FILTER_ITEM, 64));
    }

    @Test
    void theFilterItemNeverLeavesButExtrasDo() {
        byte layout = ModuleLayout.of(false, true);
        assertFalse(ModuleLayout.automationMayTake(layout, FILTER_ITEM, 1));
        assertTrue(ModuleLayout.automationMayTake(layout, FILTER_ITEM, 2));
        assertFalse(ModuleLayout.automationMayTake(layout, FILTER, 1));
    }

    @Test
    void modulesGoOnlyIntoTheirOwnSlotOneAtATime() {
        for (int slot = 0; slot < ModuleLayout.SLOTS; slot++) {
            assertEquals(slot == PULL, ModuleLayout.playerMayPlace(PULL, slot));
            assertEquals(slot == FILTER, ModuleLayout.playerMayPlace(FILTER, slot));
            assertEquals(slot == PULL, ModuleLayout.shiftClickTarget(ModuleLayout.NONE, PULL, slot));
            assertEquals(slot == FILTER, ModuleLayout.shiftClickTarget(ModuleLayout.NONE, FILTER, slot));
        }
        assertEquals(1, ModuleLayout.playerMaxStack(ModuleLayout.NONE, PULL, PULL, 16));
    }

    @Test
    void shiftClickingSkipsLockedSlots() {
        byte layout = ModuleLayout.PULL_AND_FILTER;
        assertTrue(ModuleLayout.shiftClickTarget(layout, NONE, 0));
        assertTrue(ModuleLayout.shiftClickTarget(layout, NONE, 1));
        assertFalse(ModuleLayout.shiftClickTarget(layout, NONE, PULL));
        assertFalse(ModuleLayout.shiftClickTarget(layout, NONE, FILTER));
        assertFalse(ModuleLayout.shiftClickTarget(layout, NONE, FILTER_ITEM));
    }
}
