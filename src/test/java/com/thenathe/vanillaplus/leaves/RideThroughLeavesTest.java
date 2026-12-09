package com.thenathe.vanillaplus.leaves;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RideThroughLeavesTest {
    @Test
    void olderProtocolsCountAsUnmodded() {
        assertFalse(RideThroughLeaves.acceptsProtocol(0));
        assertTrue(RideThroughLeaves.acceptsProtocol(RideThroughLeaves.PROTOCOL_VERSION));
        assertTrue(RideThroughLeaves.acceptsProtocol(RideThroughLeaves.PROTOCOL_VERSION + 1));
    }

    @Test
    void graceLastsTwoSecondsAfterTheRiderLeaves() {
        assertTrue(RideThroughLeaves.withinGrace(100, 100));
        assertTrue(RideThroughLeaves.withinGrace(140, 100));
        assertFalse(RideThroughLeaves.withinGrace(141, 100));
    }

    @Test
    void aMountNeverSteeredHasNoGrace() {
        assertFalse(RideThroughLeaves.withinGrace(5, RideThroughLeaves.neverSteered()));
        assertFalse(RideThroughLeaves.withinGrace(Integer.MIN_VALUE + 10, RideThroughLeaves.neverSteered()));
    }

    @Test
    void aTickCountThatWentBackwardsHasNoGrace() {
        // An entity's tick count restarts when it is loaded again.
        assertFalse(RideThroughLeaves.withinGrace(10, 500));
    }
}
