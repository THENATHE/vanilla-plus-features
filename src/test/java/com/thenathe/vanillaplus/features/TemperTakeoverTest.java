package com.thenathe.vanillaplus.features;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.thenathe.vanillaplus.config.ServerConfig;
import com.thenathe.vanillaplus.features.TemperTakeover.Feature;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.loader.api.Version;
import net.fabricmc.loader.api.VersionParsingException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

class TemperTakeoverTest {
    private static final Set<Feature> SINCE_0_3_0 = EnumSet.of(Feature.LIFT_CURSES, Feature.CLEAR_COST, Feature.GRIND_ENCHANTMENTS,
            Feature.KEEP_REPAIR_COST, Feature.DIAMOND_REPAIR);
    private static final Set<Feature> NOTHING = EnumSet.noneOf(Feature.class);
    private static final Set<Feature> EVERYTHING = EnumSet.allOf(Feature.class);

    private static Set<Feature> leftTo(String version) throws VersionParsingException {
        return TemperTakeover.leftTo(Version.parse(version));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0.1.0+26.4", "0.2.0+26.4", "0.2.9", "0.3.0-beta.1+26.4", "unknown"})
    void olderVersionsLeaveEverythingToThisMod(String version) throws VersionParsingException {
        assertEquals(NOTHING, leftTo(version));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0.3.0", "0.3.0+26.4", "0.3.0+27.1", "0.3.1+26.4", "0.3.12", "0.4.0-beta.1+26.4"})
    void theFirstVersionInChargeTakesFiveAndLeavesTheRest(String version) throws VersionParsingException {
        assertEquals(SINCE_0_3_0, leftTo(version));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0.4.0", "0.4.0+26.4", "0.4.0+27.1", "0.4.1+26.4", "0.10.0", "1.0.0-beta.1", "2.0.0+27.1"})
    void laterVersionsTakeEverything(String version) throws VersionParsingException {
        assertEquals(EVERYTHING, leftTo(version));
    }

    @Test
    void theMarkForClientsIsNoSetting() {
        String settings = new ServerConfig().validated().toJson();
        for (Set<Feature> left : List.of(SINCE_0_3_0, EVERYTHING)) {
            String sent = TemperTakeover.withMark(settings, left);
            assertEquals(left, TemperTakeover.leftToTemper(sent));
            assertTrue(JsonParser.parseString(sent).getAsJsonObject().get("temperInCharge").getAsBoolean(), "what 1.3.2 clients look for");
            assertEquals(settings, ServerConfig.fromJson(sent).toJson());
        }
        assertEquals(NOTHING, TemperTakeover.leftToTemper(settings));
        assertEquals(settings, TemperTakeover.withMark(settings, NOTHING), "without Temper nothing is added");
        assertEquals(settings, TemperTakeover.markSettings(settings));
    }

    @Test
    void theMarkAloneIsWhat132Sends() {
        assertEquals(SINCE_0_3_0, TemperTakeover.leftToTemper("{\"curseCleanser\": true, \"temperInCharge\": true}"));
    }

    @Test
    void namesThisVersionDoesNotKnowAreIgnored() {
        assertEquals(EnumSet.of(Feature.SAVE_CROPS),
                TemperTakeover.leftToTemper("{\"temperInCharge\": true, \"leftToTemper\": [\"SAVE_CROPS\", \"SOMETHING_NEWER\", 3, null, {}]}"));
    }

    @ParameterizedTest
    @EnumSource(Feature.class)
    void everySharedFeatureStandsDownOnlyWhereItIsLeftToTemper(Feature feature) {
        ServerConfig on = new ServerConfig().validated();
        String saved = on.toJson();
        assertTrue(feature.isActive(on, NOTHING));
        assertTrue(feature.isActive(on, EnumSet.complementOf(EnumSet.of(feature))));
        assertFalse(feature.isActive(on, EnumSet.of(feature)));
        assertEquals(saved, on.toJson(), "the saved settings stay as they are");
    }

    @Test
    void everySharedFeatureHasItsOwnSwitch() {
        ServerConfig config = new ServerConfig();
        config.curseCleanser = false;
        config.grindEnchantments = false;
        config.noRepairPenalty = false;
        config.noAnvilLimit = false;
        assertEquals(EnumSet.of(Feature.CLEAR_COST, Feature.DIAMOND_REPAIR, Feature.SAVE_CROPS, Feature.SWIFT_FLIGHT), active(config));
        config.penaltyReset = false;
        config.diamondNetheriteRepair = false;
        config.featherFallingSavesCrops = false;
        config.swiftFlight = false;
        config.curseCleanser = true;
        config.grindEnchantments = true;
        config.noRepairPenalty = true;
        config.noAnvilLimit = true;
        assertEquals(EnumSet.of(Feature.LIFT_CURSES, Feature.GRIND_ENCHANTMENTS, Feature.KEEP_REPAIR_COST, Feature.NO_ANVIL_LIMIT), active(config));
    }

    private static Set<Feature> active(ServerConfig config) {
        Set<Feature> active = EnumSet.allOf(Feature.class);
        active.removeIf(feature -> !feature.isActive(config, NOTHING));
        return active;
    }

    @ParameterizedTest
    @ValueSource(strings = {"repairs_temper", "penalty_reset_temper", "curse_cleanser_temper", "grind_enchantments_temper",
            "no_anvil_limit_temper", "feather_falling_saves_crops_temper", "swift_flight_temper"})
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
