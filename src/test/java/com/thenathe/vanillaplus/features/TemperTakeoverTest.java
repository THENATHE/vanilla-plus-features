package com.thenathe.vanillaplus.features;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.thenathe.vanillaplus.config.ServerConfig;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import net.fabricmc.loader.api.Version;
import net.fabricmc.loader.api.VersionParsingException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

class TemperTakeoverTest {
    private static boolean takesOver(String version) throws VersionParsingException {
        return TemperTakeover.takesOver(Version.parse(version));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0.1.0+26.4", "0.2.0+26.4", "0.2.9", "0.3.0-beta.1+26.4", "unknown"})
    void olderVersionsLeaveItToThisMod(String version) throws VersionParsingException {
        assertEquals(false, takesOver(version));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0.3.0", "0.3.0+26.4", "0.3.0+27.1", "0.3.1+26.4", "0.10.0", "1.0.0-beta.1", "2.0.0+27.1"})
    void theFirstVersionWithItAndEveryLaterOneTakeOver(String version) throws VersionParsingException {
        assertEquals(true, takesOver(version));
    }

    @Test
    void theMarkForClientsIsNoSetting() {
        String settings = new ServerConfig().validated().toJson();
        String sent = TemperTakeover.withMark(settings);
        assertTrue(TemperTakeover.isMarked(sent));
        assertFalse(TemperTakeover.isMarked(settings));
        assertEquals(settings, ServerConfig.fromJson(sent).toJson());
        assertEquals(settings, TemperTakeover.markSettings(settings), "without Temper nothing is added");
    }

    @ParameterizedTest
    @EnumSource(TemperTakeover.Feature.class)
    void everySharedFeatureStandsDownOnlyBesideTemper(TemperTakeover.Feature feature) {
        ServerConfig on = new ServerConfig().validated();
        String saved = on.toJson();
        assertTrue(feature.isActive(on, false));
        assertFalse(feature.isActive(on, true));
        assertEquals(saved, on.toJson(), "the saved settings stay as they are");
    }

    @Test
    void everySharedFeatureHasItsOwnSwitch() {
        ServerConfig config = new ServerConfig();
        config.curseCleanser = false;
        config.grindEnchantments = false;
        config.noRepairPenalty = false;
        assertEquals(List.of(TemperTakeover.Feature.CLEAR_COST, TemperTakeover.Feature.DIAMOND_REPAIR), active(config));
        config.penaltyReset = false;
        config.diamondNetheriteRepair = false;
        config.curseCleanser = true;
        config.grindEnchantments = true;
        config.noRepairPenalty = true;
        assertEquals(List.of(TemperTakeover.Feature.LIFT_CURSES, TemperTakeover.Feature.GRIND_ENCHANTMENTS,
                TemperTakeover.Feature.KEEP_REPAIR_COST), active(config));
    }

    private static List<TemperTakeover.Feature> active(ServerConfig config) {
        return Arrays.stream(TemperTakeover.Feature.values()).filter(feature -> feature.isActive(config, false)).toList();
    }

    @ParameterizedTest
    @ValueSource(strings = {"repairs_temper", "penalty_reset_temper", "curse_cleanser_temper", "grind_enchantments_temper"})
    void theSettingsScreenHasTextForEveryNote(String note) throws IOException {
        try (InputStream language = TemperTakeover.class.getResourceAsStream("/assets/vanilla_plus_features/lang/en_us.json")) {
            String text = new String(language.readAllBytes(), StandardCharsets.UTF_8);
            assertTrue(JsonParser.parseString(text).getAsJsonObject().has("vanilla_plus_features.note." + note));
        }
    }

    @Test
    void nobodyIsInChargeWithoutTemper() {
        assertFalse(TemperTakeover.inCharge());
    }
}
