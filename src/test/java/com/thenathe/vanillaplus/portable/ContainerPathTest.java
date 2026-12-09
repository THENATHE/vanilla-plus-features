package com.thenathe.vanillaplus.portable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** The protocol's path shape rules. */
class ContainerPathTest {
    static ContainerPath.Step step(int container, int index) {
        return new ContainerPath.Step(container, index);
    }

    @Test
    void acceptsTheShapesTheProtocolAllows() {
        assertTrue(ContainerPath.of(step(ContainerPath.PLAYER_INVENTORY, 0)).isWellFormed());
        assertTrue(ContainerPath.of(step(ContainerPath.PLAYER_INVENTORY, 35)).isWellFormed());
        assertTrue(ContainerPath.of(step(ContainerPath.PLAYER_INVENTORY, 40)).isWellFormed(), "offhand");
        assertTrue(ContainerPath.of(step(ContainerPath.ENDER_CHEST, 26)).isWellFormed());
        assertTrue(ContainerPath.of(step(ContainerPath.PLAYER_INVENTORY, 3), step(ContainerPath.SHULKER_BOX, 26)).isWellFormed());
        assertTrue(ContainerPath.of(step(ContainerPath.ENDER_CHEST, 3), step(ContainerPath.BUNDLE, 0),
                step(ContainerPath.BUNDLE, 1), step(ContainerPath.BUNDLE, 2)).isWellFormed(), "four steps");
    }

    @Test
    void rejectsEmptyAndTooDeepPaths() {
        assertFalse(new ContainerPath(List.of()).isWellFormed());
        assertFalse(ContainerPath.of(step(0, 1), step(2, 0), step(2, 0), step(2, 0), step(2, 0)).isWellFormed(), "five steps");
    }

    @Test
    void theFirstStepMustBeTheInventoryOrEnderChest() {
        assertFalse(ContainerPath.of(step(ContainerPath.BUNDLE, 0)).isWellFormed());
        assertFalse(ContainerPath.of(step(ContainerPath.SHULKER_BOX, 0)).isWellFormed());
        assertFalse(ContainerPath.of(step(7, 0)).isWellFormed());
    }

    @Test
    void theEnderChestIsOnlyAFirstStep() {
        assertFalse(ContainerPath.of(step(ContainerPath.PLAYER_INVENTORY, 0), step(ContainerPath.ENDER_CHEST, 0)).isWellFormed());
        assertFalse(ContainerPath.of(step(ContainerPath.PLAYER_INVENTORY, 0), step(ContainerPath.PLAYER_INVENTORY, 1)).isWellFormed());
    }

    @Test
    void rejectsIndicesOutOfRange() {
        assertFalse(ContainerPath.of(step(ContainerPath.PLAYER_INVENTORY, -1)).isWellFormed());
        assertFalse(ContainerPath.of(step(ContainerPath.PLAYER_INVENTORY, 36)).isWellFormed(), "armor slots");
        assertFalse(ContainerPath.of(step(ContainerPath.PLAYER_INVENTORY, 41)).isWellFormed());
        assertFalse(ContainerPath.of(step(ContainerPath.ENDER_CHEST, 27)).isWellFormed());
        assertFalse(ContainerPath.of(step(ContainerPath.PLAYER_INVENTORY, 0), step(ContainerPath.BUNDLE, 256)).isWellFormed());
    }

    @Test
    void parentAndChildWalkThePath() {
        ContainerPath root = ContainerPath.of(step(ContainerPath.PLAYER_INVENTORY, 2));
        ContainerPath child = root.child(step(ContainerPath.SHULKER_BOX, 5));
        assertEquals(2, child.depth());
        assertEquals(root, child.parent());
        assertNull(root.parent());
        assertTrue(ContainerPath.of(step(ContainerPath.ENDER_CHEST, 1)).startsInEnderChest());
        assertFalse(root.startsInEnderChest());
    }
}
