package com.thenathe.vanillaplus.features;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.thenathe.vanillaplus.config.ServerConfig;
import java.util.function.Predicate;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.SemanticVersion;
import net.fabricmc.loader.api.Version;
import net.fabricmc.loader.api.VersionParsingException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Temper, the enchantment mod, has its own rules from 0.3.0 on for everything in {@link Feature}. Beside such a version
 * this mod's own part does nothing, also with Temper's settings off, so that one mod decides. The saved settings stay as
 * they are for the day Temper is removed.
 */
public final class TemperTakeover {
    /** What this mod leaves to Temper. */
    public enum Feature {
        LIFT_CURSES("Amethyst lifts curses: Temper handles this", config -> config.curseCleanser),
        CLEAR_COST("Netherite scrap clears the cost: Temper handles this", config -> config.penaltyReset),
        GRIND_ENCHANTMENTS("Grind enchantments: off beside Temper", config -> config.grindEnchantments),
        KEEP_REPAIR_COST("Free repairs keep the cost: Temper's repair rules apply", config -> config.noRepairPenalty),
        DIAMOND_REPAIR("Diamonds repair netherite: Temper's repair rules apply", config -> config.diamondNetheriteRepair);

        private final String logLine;
        private final Predicate<ServerConfig> savedSetting;

        Feature(String logLine, Predicate<ServerConfig> savedSetting) {
            this.logLine = logLine;
            this.savedSetting = savedSetting;
        }

        /** Whether this mod does it: its setting is on and Temper isn't in charge. */
        public boolean isActive() {
            return isActive(ServerConfig.get(), IN_CHARGE);
        }

        boolean isActive(ServerConfig config, boolean temperInCharge) {
            return !temperInCharge && savedSetting.test(config);
        }
    }

    private static final Logger LOGGER = LoggerFactory.getLogger("vanilla_plus_features");
    private static final String TEMPER = "temper";
    private static final String FIRST_IN_CHARGE = "0.3.0";
    private static final String SETTINGS_MARK = "temperInCharge";

    private static final boolean IN_CHARGE = FabricLoader.getInstance().getModContainer(TEMPER)
            .map(ModContainer::getMetadata).filter(temper -> takesOver(temper.getVersion())).isPresent();

    private TemperTakeover() {
    }

    public static boolean inCharge() {
        return IN_CHARGE;
    }

    public static void initialize() {
        if (IN_CHARGE) {
            for (Feature feature : Feature.values()) {
                LOGGER.info("{}, so Vanilla+ Features leaves it alone.", feature.logLine);
            }
        }
    }

    /**
     * The settings as sent to a client, with a mark if Temper is in charge here: which mods the client has says nothing
     * about the server. It isn't a setting, so it is never saved, and clients that don't know it ignore it.
     */
    public static String markSettings(String json) {
        return IN_CHARGE ? withMark(json) : json;
    }

    static String withMark(String json) {
        JsonObject settings = JsonParser.parseString(json).getAsJsonObject();
        settings.addProperty(SETTINGS_MARK, true);
        return settings.toString();
    }

    /** Whether settings a server sent carry the mark. The text must be readable JSON. */
    public static boolean isMarked(String json) {
        return JsonParser.parseString(json).getAsJsonObject().has(SETTINGS_MARK);
    }

    /** Build metadata such as "+26.4" plays no part in comparing versions. */
    static boolean takesOver(Version temper) {
        try {
            return temper instanceof SemanticVersion && temper.compareTo(SemanticVersion.parse(FIRST_IN_CHARGE)) >= 0;
        } catch (VersionParsingException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
