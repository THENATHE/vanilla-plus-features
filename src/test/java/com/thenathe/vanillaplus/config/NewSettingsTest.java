package com.thenathe.vanillaplus.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
}
