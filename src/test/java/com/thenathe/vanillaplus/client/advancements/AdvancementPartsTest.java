package com.thenathe.vanillaplus.client.advancements;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class AdvancementPartsTest {
    @Test
    void thePanelGoesLeftOfABoxThatRunsRight() {
        // Icon at 420, vanilla's box 200 wide runs right to 620; the 300-wide panel ends 4 short of the icon.
        assertEquals(116, AdvancementParts.panelX(854, 420, 200, 300));
    }

    @Test
    void withNoRoomOnTheLeftThePanelGoesRightOfTheBox() {
        assertEquals(304, AdvancementParts.panelX(854, 100, 200, 300));
    }

    @Test
    void nearTheRightEdgeTheBoxRunsLeftAndThePanelGoesRightOfIt() {
        // The box can't fit to the right, so vanilla draws it ending at the icon's right edge (750 + 26).
        assertEquals(780, AdvancementParts.panelX(1100, 750, 330, 300));
    }

    @Test
    void withRoomOnNeitherSideThePanelTakesTheWiderOne() {
        assertEquals(8, AdvancementParts.panelX(427, 230, 150, 300));
    }
}
