package com.thenathe.vanillaplus.client.advancements;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class CriterionNamesTest {
    @Test
    void namespacedNamesLoseTheirNamespace() {
        assertEquals("Used totem", CriterionNames.prettify("minecraft:used_totem"));
    }

    @Test
    void pathsKeepTheirLastPart() {
        assertEquals("Warped forest", CriterionNames.prettify("minecraft:nether/warped_forest"));
    }

    @Test
    void plainNamesAreTidied() {
        assertEquals("Has the recipe", CriterionNames.prettify("has_the_recipe"));
        assertEquals("Explore", CriterionNames.prettify("explore"));
    }

    @Test
    void oddNamesAreStillShown() {
        assertEquals("Minecraft:", CriterionNames.prettify("minecraft:"));
    }
}
