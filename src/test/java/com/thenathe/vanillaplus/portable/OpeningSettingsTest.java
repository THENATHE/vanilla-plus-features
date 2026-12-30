package com.thenathe.vanillaplus.portable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.thenathe.vanillaplus.config.ServerConfig;
import org.junit.jupiter.api.Test;

/** The settings for opening from items, and the wheel protocol's kinds. */
class OpeningSettingsTest {
    @Test
    void anOlderFileKeepsStationsOffAndCountsOpenings() {
        ServerConfig loaded = ServerConfig.fromJson("{\"version\": 1, \"openShulkerBoxes\": false}");
        assertFalse(loaded.openStations);
        assertTrue(loaded.openingCounts);
        assertFalse(loaded.openShulkerBoxes);
    }

    @Test
    void anOlderClientsEditLeavesTheNewSettingsAlone() {
        ServerConfig onServer = new ServerConfig().validated();
        onServer.openStations = true;
        onServer.openingCounts = false;
        JsonObject sent = JsonParser.parseString(onServer.toJson()).getAsJsonObject();
        sent.remove("openStations");
        sent.remove("openingCounts");
        ServerConfig changed = onServer.changedBy(sent.toString());
        assertTrue(changed.openStations);
        assertFalse(changed.openingCounts);
    }

    @Test
    void theWheelProtocolStillKnowsOnlyBoxesAndEnderChests() {
        assertEquals(PortableKind.SHULKER_BOX, PortableKind.byId(0));
        assertEquals(PortableKind.ENDER_CHEST, PortableKind.byId(1));
        assertNull(PortableKind.byId(2));
        assertEquals(0, PortableKind.SHULKER_BOX.id());
        assertEquals(1, PortableKind.ENDER_CHEST.id());
    }
}
