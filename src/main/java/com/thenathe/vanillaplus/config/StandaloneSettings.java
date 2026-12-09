package com.thenathe.vanillaplus.config;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.thenathe.vanillaplus.protection.config.ConfigManager;
import com.thenathe.vanillaplus.protection.config.ModConfig;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Brings the settings of the two mods merged into this one across, once. Vanilla Chalk kept them in
 * {@code config/vanilla_chalk.json} and Vanilla Friendly Protection and Shop in {@code config/preciousstones.json}.
 *
 * <p>A section is imported only while the server settings file has never held it, so after the first start the
 * settings screen and {@code vanilla_plus_features-server.json} are the only place they live. The old files are
 * read, never changed or deleted, so they stay behind as a record of what was imported.
 */
final class StandaloneSettings {
    private static final Logger LOGGER = LoggerFactory.getLogger("vanilla_plus_features");
    private static final Gson GSON = new Gson();

    private StandaloneSettings() {
    }

    /**
     * Fills in the merged sections {@code rawJson} lacks, from the old files where they exist.
     *
     * @return whether {@code settings} gained a section, so the server settings file should be written
     */
    static boolean importMissing(ServerConfig settings, String rawJson) {
        JsonObject written;
        try {
            written = JsonParser.parseString(rawJson).getAsJsonObject();
        } catch (JsonParseException | IllegalStateException unreadable) {
            return false;
        }
        Path configDir = FabricLoader.getInstance().getConfigDir();
        boolean changed = false;
        if (!written.has("chalk")) {
            importChalk(settings, configDir.resolve("vanilla_chalk.json"));
            changed = true;
        }
        if (!written.has("protectionSettings")) {
            importProtection(settings, configDir.resolve("preciousstones.json"));
            changed = true;
        }
        return changed;
    }

    private static void importChalk(ServerConfig settings, Path file) {
        if (!Files.isRegularFile(file)) {
            return;
        }
        try {
            ChalkFile chalk = GSON.fromJson(Files.readString(file), ChalkFile.class);
            if (chalk == null) {
                return;
            }
            settings.chalkParticles = chalk.emitParticles;
            settings.chalkGlowLight = chalk.glowMarksEmitLight;
            settings.chalkGlowLightLevel = chalk.glowLightLevel;
            settings.chalkWaterRemovesMarks = chalk.waterRemovesMarks;
            settings.chalkViewDistance = chalk.markViewDistance;
            settings.validated();
            LOGGER.info("Imported the Vanilla Chalk settings from {}. That file is no longer read and can be deleted.", file);
        } catch (IOException | JsonParseException failure) {
            LOGGER.warn("Couldn't read {}; chalk starts with the default settings", file, failure);
        }
    }

    private static void importProtection(ServerConfig settings, Path file) {
        if (!Files.isRegularFile(file)) {
            return;
        }
        ModConfig imported = ConfigManager.readStandalone(file);
        if (imported == null) {
            LOGGER.warn("Couldn't read {}; protection and shops start with the default settings", file);
            return;
        }
        settings.protectionSettings = imported;
        LOGGER.info("Imported the Protection and Shop settings from {}. That file is no longer read and can be deleted.", file);
    }

    /** The fields of Vanilla Chalk's settings file, with its defaults for any it lacks. */
    private static final class ChalkFile {
        boolean emitParticles = true;
        boolean glowMarksEmitLight = true;
        int glowLightLevel = 7;
        boolean waterRemovesMarks = false;
        int markViewDistance = 48;
    }
}
