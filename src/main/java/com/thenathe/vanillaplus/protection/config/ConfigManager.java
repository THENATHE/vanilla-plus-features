package com.thenathe.vanillaplus.protection.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.thenathe.vanillaplus.protection.ProtectionAndShops;
import com.thenathe.vanillaplus.config.ServerConfig;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;

public final class ConfigManager {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
	private final Map<String, FieldDefinition> byId = new HashMap<>();
	private final Map<Block, FieldDefinition> byBlock = new HashMap<>();
	private final Set<Block> unbreakableBlocks = new HashSet<>();
	private ModConfig config = ModConfig.defaults();

	/** Takes the protection settings from the Vanilla+ Features server settings and indexes them. */
	public void load() {
		config = ServerConfig.get().protectionSettings;
		if (renamePrefix(config)) {
			ServerConfig.save();
		}
		validateAndIndex();
	}

	/**
	 * Reads a config/preciousstones.json written by the standalone mod, bringing an older layout up to date the way
	 * the standalone mod did on load. The file itself is left as it is. Returns null when it can't be read.
	 */
	public static ModConfig readStandalone(final Path file) {
		ModConfig read;
		try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
			read = GSON.fromJson(reader, ModConfig.class);
		} catch (IOException | JsonParseException exception) {
			ProtectionAndShops.LOGGER.error("Could not read {}.", file, exception);
			return null;
		}
		if (read == null) return null;
		if (read.configVersion > ModConfig.CURRENT_VERSION) {
			ProtectionAndShops.LOGGER.warn("{} uses future config version {}; importing the settings this version knows.",
				file, read.configVersion);
		}
		if (read.configVersion < 2) migrateToVersion2(read);
		read.configVersion = ModConfig.CURRENT_VERSION;
		renamePrefix(read);
		return read;
	}

	private static boolean renamePrefix(final ModConfig config) {
		if (config.messagePrefix == null || config.messagePrefix.isBlank()
			|| "[PreciousStones]".equals(config.messagePrefix.trim())) {
			config.messagePrefix = "[Protection] ";
			return true;
		}
		return false;
	}

	private static void migrateToVersion2(final ModConfig config) {
		if (config.fieldTypes == null) config.fieldTypes = new java.util.ArrayList<>();
		Set<String> retiredDefaults = Set.of(
			"city_plot", "entry_bouncer", "peace_keeper", "proximity_snitch", "god_stone", "miners_haste"
		);
		config.fieldTypes.removeIf(definition -> definition != null && retiredDefaults.contains(definition.normalizedId()));

		for (FieldDefinition definition : config.fieldTypes) {
			if (definition == null || !"city_protection".equals(definition.normalizedId())) continue;
			if ("City Protection".equals(definition.title)) definition.title = "Protection Field";
			if (definition.radius == 20) definition.radius = 10;
			definition.radiusIncreasePerAdditionalStone = Math.max(0, definition.radius / 2);
			definition.preventDoors = definition.preventUse;
			definition.preventFenceGates = definition.preventUse;
			boolean snitchWasEnabled = definition.snitch;
			definition.snitch = true;
			if (definition.toggleableFlags == null) definition.toggleableFlags = new java.util.ArrayList<>();
			if (definition.disabledByDefault == null) definition.disabledByDefault = new java.util.ArrayList<>();
			if (!snitchWasEnabled && !definition.disabledByDefault.contains("snitch")) {
				definition.disabledByDefault.add("snitch");
			}
			definition.toggleableFlags.removeIf(value -> {
				String normalized = value == null ? "" : value.toLowerCase(Locale.ROOT);
				return normalized.equals("welcomemessage") || normalized.equals("farewellmessage")
					|| normalized.equals("entryalert") || normalized.equals("prevententry");
			});
			for (String flag : java.util.List.of("preventUse", "preventDoors", "preventFenceGates", "protectContainers", "preventPvp", "snitch")) {
				if (!definition.toggleableFlags.contains(flag)) definition.toggleableFlags.add(flag);
			}
		}
		config.configVersion = 2;
	}

	private void validateAndIndex() {
		byId.clear();
		byBlock.clear();
		unbreakableBlocks.clear();
		if (config.fieldTypes == null) {
			config.fieldTypes = new java.util.ArrayList<>();
		}

		for (FieldDefinition definition : config.fieldTypes) {
			if (definition == null) {
				continue;
			}
			String id = definition.normalizedId();
			if (byId.containsKey(id)) {
				ProtectionAndShops.LOGGER.warn("Ignoring duplicate field id '{}' in the protection settings.", id);
				continue;
			}
			Identifier blockId = definition.block == null ? null : Identifier.tryParse(definition.block);
			if (blockId == null || !BuiltInRegistries.BLOCK.containsKey(blockId)) {
				ProtectionAndShops.LOGGER.warn("Ignoring field '{}' because '{}' is not a valid block id.", id, definition.block);
				continue;
			}
			Block block = BuiltInRegistries.BLOCK.getValue(blockId);
			if (block == Blocks.AIR || byBlock.containsKey(block)) {
				ProtectionAndShops.LOGGER.warn("Ignoring field '{}' because its block is air or already assigned.", id);
				continue;
			}
			definition.id = id;
			if (definition.title == null || definition.title.isBlank()) definition.title = id;
			definition.radius = Math.max(0, definition.radius);
			definition.height = Math.max(0, definition.height);
			if (definition.radiusIncreasePerAdditionalStone < 0) {
				definition.radiusIncreasePerAdditionalStone = Math.max(0, definition.radius / 2);
			}
			definition.maxPerPlayer = Math.max(0, definition.maxPerPlayer);
			if (definition.toggleableFlags == null) definition.toggleableFlags = new java.util.ArrayList<>();
			if (definition.disabledByDefault == null) definition.disabledByDefault = new java.util.ArrayList<>();
			byId.put(id, definition);
			byBlock.put(block, definition);
		}
		if (config.unbreakableBlocks == null) config.unbreakableBlocks = new java.util.ArrayList<>();
		for (String value : config.unbreakableBlocks) {
			Identifier blockId = Identifier.tryParse(value);
			if (blockId == null || !BuiltInRegistries.BLOCK.containsKey(blockId)) {
				ProtectionAndShops.LOGGER.warn("Ignoring invalid unbreakable block id '{}'.", value);
				continue;
			}
			Block block = BuiltInRegistries.BLOCK.getValue(blockId);
			if (block == Blocks.AIR || byBlock.containsKey(block)) {
				ProtectionAndShops.LOGGER.warn("Ignoring unbreakable block '{}' because it is air or is already a field block.", value);
				continue;
			}
			unbreakableBlocks.add(block);
		}
		if (ProtectionAndShops.DEBUG.consoleEnabled()) ProtectionAndShops.LOGGER.info("[Protection] Loaded {} field types.", byId.size());
	}

	public ModConfig config() {
		return config;
	}

	public FieldDefinition byId(final String id) {
		return id == null ? null : byId.get(id.toLowerCase(Locale.ROOT));
	}

	public FieldDefinition byBlock(final Block block) {
		return byBlock.get(block);
	}

	public Map<String, FieldDefinition> definitions() {
		return Map.copyOf(byId);
	}

	public boolean isUnbreakable(final Block block) {
		return unbreakableBlocks.contains(block);
	}
}
