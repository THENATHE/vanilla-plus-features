package com.thenathe.vanillaplus.petcare;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

class HealthierPetsTest {
    final Identifier wolf = Identifier.withDefaultNamespace("wolf");

    @Test
    void readsAnOverrideByShortOrFullName() {
        assertEquals(1.0, HealthierPets.override("wolf=100", wolf));
        assertEquals(2.5, HealthierPets.override("cat=10, minecraft:wolf = 250", wolf));
    }

    @Test
    void otherKindsAndBrokenEntriesFallBackToTheShared() {
        assertNull(HealthierPets.override("", wolf));
        assertNull(HealthierPets.override("cat=100,parrot=50", wolf));
        assertNull(HealthierPets.override("wolf", wolf));
        assertNull(HealthierPets.override("wolf=lots", wolf));
        assertNull(HealthierPets.override("wolf=NaN", wolf));
    }

    @Test
    void modTypesNeedTheirNamespace() {
        Identifier modded = Identifier.fromNamespaceAndPath("example", "wolf");
        assertNull(HealthierPets.override("wolf=100", modded));
        assertEquals(0.5, HealthierPets.override("example:wolf=50", modded));
    }

    @Test
    void overridesStayInRange() {
        assertEquals(0.0, HealthierPets.override("wolf=-40", wolf));
        assertEquals(10.0, HealthierPets.override("wolf=5000", wolf));
    }
}
