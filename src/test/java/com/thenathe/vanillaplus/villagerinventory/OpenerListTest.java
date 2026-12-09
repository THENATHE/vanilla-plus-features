package com.thenathe.vanillaplus.villagerinventory;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

class OpenerListTest {
    static final Identifier STICK = Identifier.withDefaultNamespace("stick");
    static final Identifier BONE = Identifier.withDefaultNamespace("bone");

    @Test
    void listedItemsOpen() {
        assertTrue(VillagerInventories.opens("minecraft:stick", STICK));
        assertTrue(VillagerInventories.opens("stick", STICK), "the minecraft namespace is assumed");
        assertTrue(VillagerInventories.opens(" minecraft:bone , minecraft:stick ", STICK), "spaces around entries");
        assertFalse(VillagerInventories.opens("minecraft:stick", BONE));
        assertFalse(VillagerInventories.opens("minecraft:stick", null), "an empty hand with an item listed");
    }

    @Test
    void anEmptyListMeansAnEmptyHand() {
        assertTrue(VillagerInventories.opens("", null));
        assertTrue(VillagerInventories.opens(" , minecraft:air", null), "air and blanks count as nothing listed");
        assertTrue(VillagerInventories.opens(null, null));
        assertFalse(VillagerInventories.opens("", STICK));
    }

    @Test
    void aTypoOpensNothing() {
        assertFalse(VillagerInventories.opens("Not An Item!", null), "a typo doesn't turn on empty-hand opening");
        assertFalse(VillagerInventories.opens("Not An Item!", STICK));
    }
}
