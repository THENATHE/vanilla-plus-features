package com.thenathe.vanillaplus.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.thenathe.vanillaplus.client.bars.LayerColours;
import com.thenathe.vanillaplus.client.settings.Accent;
import com.thenathe.vanillaplus.client.settings.SettingsStyle;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** This client's own choices, in {@code config/vanilla_plus_features-client.json}. */
public final class ClientConfig {
    private static final Logger LOGGER = LoggerFactory.getLogger("vanilla_plus_features");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("vanilla_plus_features-client.json");
    private static ClientConfig current;

    // How the settings screen looks. House is the default; the Minecraft look stays one click away.
    public SettingsStyle style = SettingsStyle.HOUSE;
    public boolean lightMode = false;
    public Accent accent = Accent.BLUE;

    public boolean returnToInventory = true;
    public boolean creativeOpening = true;
    public boolean tooltipHint = true;
    public boolean closeButton = true;
    public boolean openItemOverlay = true;
    public boolean keepPointer = true;

    // Screens
    public boolean roomyAdvancements = true;
    public boolean advancementParts = true;
    public boolean roomyStonecutter = true;
    public boolean rememberStonecutterRecipe = true;
    public boolean stonecutterRefill = true;

    // Health and armour bars
    public boolean compactBars = true;
    public boolean compactHealth = true;
    public boolean compactArmour = true;
    public boolean toughnessBar = true;
    public boolean layerCounters = true;
    public int layerColour = LayerColours.DEFAULT;
    public boolean ridingKeepsBars = true;

    public static ClientConfig get() {
        if (current == null) {
            current = load();
        }
        return current;
    }

    private static ClientConfig load() {
        if (Files.isRegularFile(FILE)) {
            try {
                ClientConfig read = GSON.fromJson(Files.readString(FILE), ClientConfig.class);
                if (read != null) {
                    return read.withMissingFilledIn();
                }
            } catch (IOException | RuntimeException failure) {
                LOGGER.warn("Couldn't read {}; using defaults", FILE, failure);
            }
        }
        return new ClientConfig();
    }

    /** A file from an older version may lack newer fields, which Gson leaves null. */
    private ClientConfig withMissingFilledIn() {
        ClientConfig defaults = new ClientConfig();
        if (style == null) {
            style = defaults.style;
        }
        if (accent == null) {
            accent = defaults.accent;
        }
        return this;
    }

    public static void save() {
        try {
            Files.createDirectories(FILE.getParent());
            // Write beside the real file first so a crash mid-write can't leave it half written.
            Path temporary = FILE.resolveSibling(FILE.getFileName() + ".tmp");
            Files.writeString(temporary, GSON.toJson(get()));
            Files.move(temporary, FILE, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException failure) {
            LOGGER.warn("Couldn't save {}", FILE, failure);
        }
    }
}
