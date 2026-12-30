package com.thenathe.vanillaplus.features;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.thenathe.vanillaplus.config.ServerConfig;
import java.util.EnumSet;
import java.util.Set;
import java.util.function.Predicate;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.SemanticVersion;
import net.fabricmc.loader.api.Version;
import net.fabricmc.loader.api.VersionParsingException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Temper, the enchantment mod, has its own rules for everything in {@link Feature}, each from some version on. Beside such
 * a version this mod's own part does nothing, also with Temper's settings off, so that one mod decides. The saved settings
 * stay as they are for the day Temper is removed.
 */
public final class TemperTakeover {
    private static final String FIRST_IN_CHARGE = "0.3.0";
    private static final String TAKING_MORE = "0.4.0";

    /** What this mod leaves to Temper, and the first Temper version that does it. */
    public enum Feature {
        LIFT_CURSES(FIRST_IN_CHARGE, "Amethyst lifts curses: Temper handles this", config -> config.curseCleanser),
        CLEAR_COST(FIRST_IN_CHARGE, "Netherite scrap clears the cost: Temper handles this", config -> config.penaltyReset),
        GRIND_ENCHANTMENTS(FIRST_IN_CHARGE, "Grind enchantments: off beside Temper", config -> config.grindEnchantments),
        KEEP_REPAIR_COST(FIRST_IN_CHARGE, "Free repairs keep the cost: Temper's repair rules apply", config -> config.noRepairPenalty),
        DIAMOND_REPAIR(FIRST_IN_CHARGE, "Diamonds repair netherite: Temper's repair rules apply", config -> config.diamondNetheriteRepair),
        NO_ANVIL_LIMIT(TAKING_MORE, "Anvils are never too expensive: Temper handles this", config -> config.noAnvilLimit),
        SAVE_CROPS(TAKING_MORE, "Feather Falling saves crops: Temper handles this", config -> config.featherFallingSavesCrops),
        SWIFT_FLIGHT(TAKING_MORE, "Swift Flight: Temper's Swiftness replaces it", config -> config.swiftFlight);

        private final String since;
        private final String logLine;
        private final Predicate<ServerConfig> savedSetting;

        Feature(String since, String logLine, Predicate<ServerConfig> savedSetting) {
            this.since = since;
            this.logLine = logLine;
            this.savedSetting = savedSetting;
        }

        /** Whether this mod does it: its setting is on and it isn't left to Temper. */
        public boolean isActive() {
            return isActive(ServerConfig.get(), LEFT_TO_TEMPER);
        }

        boolean isActive(ServerConfig config, Set<Feature> leftToTemper) {
            return !leftToTemper.contains(this) && savedSetting.test(config);
        }
    }

    private static final Logger LOGGER = LoggerFactory.getLogger("vanilla_plus_features");
    private static final String TEMPER = "temper";
    private static final String SETTINGS_MARK = "temperInCharge";
    private static final String SETTINGS_LIST = "leftToTemper";

    private static final Set<Feature> LEFT_TO_TEMPER = FabricLoader.getInstance().getModContainer(TEMPER)
            .map(temper -> leftTo(temper.getMetadata().getVersion())).orElseGet(() -> EnumSet.noneOf(Feature.class));
    private static final boolean GRINDSTONES_FREE_WEARERS = FabricLoader.getInstance().getModContainer(TEMPER)
            .map(temper -> temper.getMetadata().getVersion())
            .filter(version -> version instanceof SemanticVersion && isAtLeast(version, TAKING_MORE)).isPresent();

    private TemperTakeover() {
    }

    /** Whether Temper is in charge of the grindstone and the anvil's repairs, which it is from the first version on. */
    public static boolean inCharge() {
        return !LEFT_TO_TEMPER.isEmpty();
    }

    /** Whether an amethyst shard used on a placed grindstone frees whoever wears armour with Curse of Binding. */
    public static boolean grindstonesFreeWearers() {
        return GRINDSTONES_FREE_WEARERS;
    }

    /** What is left to the Temper installed here; empty without one. */
    public static Set<Feature> leftToTemper() {
        return LEFT_TO_TEMPER;
    }

    public static void initialize() {
        for (Feature feature : LEFT_TO_TEMPER) {
            LOGGER.info("{}, so Vanilla+ Features leaves it alone.", feature.logLine);
        }
    }

    /**
     * The settings as sent to a client, with a mark if Temper is in charge here and the names of what is left to it: which
     * mods the client has says nothing about the server. Neither is a setting, so they are never saved, and clients that
     * don't know them ignore them.
     */
    public static String markSettings(String json) {
        return withMark(json, LEFT_TO_TEMPER);
    }

    static String withMark(String json, Set<Feature> leftToTemper) {
        if (leftToTemper.isEmpty()) {
            return json;
        }
        JsonObject settings = JsonParser.parseString(json).getAsJsonObject();
        settings.addProperty(SETTINGS_MARK, true);
        JsonArray names = new JsonArray();
        leftToTemper.forEach(feature -> names.add(feature.name()));
        settings.add(SETTINGS_LIST, names);
        return settings.toString();
    }

    /**
     * What a server leaves to Temper, read from the settings it sent, which must be readable JSON. A server on 1.3.2 sends
     * the mark alone, which stands for everything that version left to Temper.
     */
    public static Set<Feature> leftToTemper(String json) {
        JsonObject settings = JsonParser.parseString(json).getAsJsonObject();
        Set<Feature> left = EnumSet.noneOf(Feature.class);
        if (!settings.has(SETTINGS_MARK)) {
            return left;
        }
        JsonElement names = settings.get(SETTINGS_LIST);
        for (Feature feature : Feature.values()) {
            boolean named = names instanceof JsonArray list ? list.asList().stream().anyMatch(name -> isName(name, feature))
                    : feature.since.equals(FIRST_IN_CHARGE);
            if (named) {
                left.add(feature);
            }
        }
        return left;
    }

    private static boolean isName(JsonElement name, Feature feature) {
        return name.isJsonPrimitive() && name.getAsString().equals(feature.name());
    }

    /** What is left to this version of Temper. Build metadata such as "+26.4" plays no part in comparing versions. */
    static Set<Feature> leftTo(Version temper) {
        Set<Feature> left = EnumSet.noneOf(Feature.class);
        if (!(temper instanceof SemanticVersion)) {
            return left;
        }
        for (Feature feature : Feature.values()) {
            if (isAtLeast(temper, feature.since)) {
                left.add(feature);
            }
        }
        return left;
    }

    private static boolean isAtLeast(Version temper, String since) {
        try {
            return temper.compareTo(SemanticVersion.parse(since)) >= 0;
        } catch (VersionParsingException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
