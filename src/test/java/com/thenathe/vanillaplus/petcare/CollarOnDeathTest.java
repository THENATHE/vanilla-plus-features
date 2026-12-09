package com.thenathe.vanillaplus.petcare;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.thenathe.vanillaplus.config.ServerConfig;
import org.junit.jupiter.api.Test;

/** Which dying animals leave a collar, with "every tamed pet leaves a collar" on and off. */
class CollarOnDeathTest {
    private static ServerConfig settings(boolean petCollars, boolean everyPet) {
        ServerConfig settings = new ServerConfig().validated();
        settings.petCollars = petCollars;
        settings.everyPetLeavesCollar = everyPet;
        return settings;
    }

    @Test
    void everyTamedPetLeavesACollarByDefault() {
        ServerConfig defaults = new ServerConfig();
        assertTrue(defaults.everyPetLeavesCollar);
        assertEquals(CollarOnDeath.SAVED, CollarOnDeath.decide(defaults, false, true));
        assertEquals(CollarOnDeath.SAVED, CollarOnDeath.decide(defaults, true, true), "a collared pet is saved once, like any other");
    }

    @Test
    void wildAndOwnerlessAnimalsNeverLeaveOne() {
        ServerConfig defaults = new ServerConfig();
        assertEquals(CollarOnDeath.NOTHING, CollarOnDeath.decide(defaults, false, false));
        assertEquals(CollarOnDeath.NOTHING, CollarOnDeath.decide(settings(true, false), false, false));
        assertEquals(CollarOnDeath.NOTHING, CollarOnDeath.decide(settings(false, true), false, false));
    }

    @Test
    void switchedOffOnlyCollaredPetsLeaveOne() {
        ServerConfig onlyWorn = settings(true, false);
        assertEquals(CollarOnDeath.NOTHING, CollarOnDeath.decide(onlyWorn, false, true));
        assertEquals(CollarOnDeath.SAVED, CollarOnDeath.decide(onlyWorn, true, true));
    }

    @Test
    void aWornCollarIsNeverLost() {
        // Feature off, or the animal no longer a pet (untamed or ownerless): it dies as usual and drops a blank collar.
        assertEquals(CollarOnDeath.BLANK_COLLAR, CollarOnDeath.decide(settings(false, true), true, true));
        assertEquals(CollarOnDeath.BLANK_COLLAR, CollarOnDeath.decide(settings(false, false), true, true));
        assertEquals(CollarOnDeath.BLANK_COLLAR, CollarOnDeath.decide(settings(true, true), true, false));
        assertEquals(CollarOnDeath.BLANK_COLLAR, CollarOnDeath.decide(settings(true, false), true, false));
    }

    @Test
    void featureOffLeavesNothingForUncollaredPets() {
        assertEquals(CollarOnDeath.NOTHING, CollarOnDeath.decide(settings(false, true), false, true));
    }

    @Test
    void aSettingsFileFrom130LoadsWithEveryValueAndTheNewDefault() {
        // What 1.3.0 wrote: every key of this version but the new one, here with a few values changed from the defaults.
        JsonObject written = JsonParser.parseString(new ServerConfig().validated().toJson()).getAsJsonObject();
        written.remove("everyPetLeavesCollar");
        written.addProperty("callDog", false);
        written.addProperty("healthierPets", false);
        written.addProperty("petHealthBonus", 1.25);
        written.addProperty("graveDespawnTicks", 4000);

        ServerConfig loaded = ServerConfig.fromJson(written.toString());
        assertTrue(loaded.everyPetLeavesCollar, "the new setting starts on for an updating server");
        assertTrue(loaded.petCollars);
        assertFalse(loaded.callDog);
        assertFalse(loaded.healthierPets);
        assertEquals(1.25, loaded.petHealthBonus);

        JsonObject reread = JsonParser.parseString(loaded.toJson()).getAsJsonObject();
        assertTrue(reread.remove("everyPetLeavesCollar").getAsBoolean());
        assertEquals(written, reread, "every 1.3.0 value comes back unchanged");
    }

    @Test
    void aServerThatSwitchedCollarsOffKeepsThemOff() {
        ServerConfig loaded = ServerConfig.fromJson("{\"version\": 1, \"petCollars\": false}");
        assertFalse(loaded.petCollars);
        assertTrue(loaded.everyPetLeavesCollar, "the new setting keeps its default; collars stay off as a whole");
        assertEquals(CollarOnDeath.NOTHING, CollarOnDeath.decide(loaded, false, true));
    }

    @Test
    void theNewSettingIsSavedAndReadBack() {
        ServerConfig off = settings(true, false);
        assertFalse(ServerConfig.fromJson(off.toJson()).everyPetLeavesCollar);
    }
}
