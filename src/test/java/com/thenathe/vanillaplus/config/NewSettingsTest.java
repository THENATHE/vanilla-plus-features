package com.thenathe.vanillaplus.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

/** The villager, trading, spawning and outpost settings: filled in for older files and kept in range. */
class NewSettingsTest {
    @Test
    void anOlderFileGetsTheDefaultsAndKeepsItsOwnValues() {
        ServerConfig loaded = ServerConfig.fromJson("{\"version\": 1, \"beaconMaximumLayers\": 3, \"callDog\": false}");
        ServerConfig defaults = new ServerConfig();

        assertEquals(3, loaded.beaconMaximumLayers);
        assertFalse(loaded.callDog);
        assertTrue(loaded.villagerInventories);
        assertEquals(defaults.villagerInventoryOpeners, loaded.villagerInventoryOpeners);
        assertTrue(loaded.bulkTrading);
        assertTrue(loaded.mobCounts);
        assertFalse(loaded.perPlayerSpawning, "per-player mode stays off until chosen");
        assertEquals(70, loaded.monsterCount);
        assertEquals(10, loaded.creatureCount);
        assertEquals(15, loaded.ambientCount);
        assertEquals(5, loaded.axolotlCount);
        assertEquals(5, loaded.undergroundWaterCreatureCount);
        assertEquals(5, loaded.waterCreatureCount);
        assertEquals(20, loaded.waterAmbientCount);
        assertTrue(loaded.clearableOutposts);
        assertEquals(100, loaded.outpostKillsNeeded);
    }

    @Test
    void turtleShellBoxesStartOnAndStayOffOnceSwitchedOff() {
        assertTrue(ServerConfig.fromJson("{\"version\": 1}").turtleShellBox);
        assertFalse(ServerConfig.fromJson("{\"version\": 1, \"turtleShellBox\": false}").turtleShellBox);
    }

    @Test
    void countsStayBetweenOffAndThreeTimesVanilla() {
        ServerConfig loaded = ServerConfig.fromJson("{\"monsterCount\": 9999, \"creatureCount\": -4, \"waterAmbientCount\": 0}");
        assertEquals(210, loaded.monsterCount);
        assertEquals(0, loaded.creatureCount);
        assertEquals(0, loaded.waterAmbientCount, "0 switches a category off and is kept");
    }

    @Test
    void otherNumbersAreClamped() {
        ServerConfig loaded = ServerConfig.fromJson(
                "{\"afkMinutes\": 0, \"outpostKillsNeeded\": 50000, \"outpostRadius\": 2, \"villagerInventoryOpeners\": null}");
        assertEquals(ServerConfig.MIN_AFK_MINUTES, loaded.afkMinutes);
        assertEquals(ServerConfig.MAX_OUTPOST_KILLS, loaded.outpostKillsNeeded);
        assertEquals(ServerConfig.MIN_OUTPOST_RADIUS, loaded.outpostRadius);
        assertEquals(new ServerConfig().villagerInventoryOpeners, loaded.villagerInventoryOpeners);

        ServerConfig low = ServerConfig.fromJson("{\"outpostKillsNeeded\": 0, \"outpostRadius\": 500, \"afkMinutes\": 600}");
        assertEquals(1, low.outpostKillsNeeded);
        assertEquals(ServerConfig.MAX_OUTPOST_RADIUS, low.outpostRadius);
        assertEquals(ServerConfig.MAX_AFK_MINUTES, low.afkMinutes);
    }

    @Test
    void aFileFrom132GetsTheAnvilAndCropSettingsSwitchedOn() {
        ServerConfig loaded = ServerConfig.fromJson("{\"version\": 1, \"penaltyResetCost\": 7, \"noRepairPenalty\": false}");
        assertTrue(loaded.noAnvilLimit);
        assertTrue(loaded.featherFallingSavesCrops);
        assertEquals(7, loaded.penaltyResetCost);
        assertFalse(loaded.noRepairPenalty);

        ServerConfig off = ServerConfig.fromJson("{\"noAnvilLimit\": false, \"featherFallingSavesCrops\": false}").copy();
        assertFalse(off.noAnvilLimit);
        assertFalse(off.featherFallingSavesCrops);
    }

    @Test
    void settingsAnOlderClientDoesNotKnowStayAsTheyAre() {
        ServerConfig onServer = new ServerConfig().validated();
        onServer.noAnvilLimit = false;
        onServer.featherFallingSavesCrops = false;
        JsonObject sent = JsonParser.parseString(onServer.toJson()).getAsJsonObject();
        sent.remove("noAnvilLimit");
        sent.remove("featherFallingSavesCrops");
        sent.addProperty("penaltyResetCost", 12);
        sent.addProperty("swiftFlight", false);

        ServerConfig changed = onServer.changedBy(sent.toString());
        assertFalse(changed.noAnvilLimit);
        assertFalse(changed.featherFallingSavesCrops);
        assertEquals(12, changed.penaltyResetCost);
        assertFalse(changed.swiftFlight);
        assertEquals(1, onServer.penaltyResetCost, "the settings in use only change once these replace them");
    }

    @Test
    void settingsFromAClientOfThisVersionAreTakenWhole() {
        ServerConfig onServer = new ServerConfig().validated();
        ServerConfig edited = onServer.copy();
        edited.noAnvilLimit = false;
        edited.armoredElytraCost = 1000;
        ServerConfig changed = onServer.changedBy(edited.toJson());
        assertEquals(edited.validated().toJson(), changed.toJson());
        for (String unreadable : new String[] {"", "null", "[]", "3", "{\"penaltyResetCost\": \"many\"}", "{"}) {
            assertNull(onServer.changedBy(unreadable), unreadable);
        }
    }
}
