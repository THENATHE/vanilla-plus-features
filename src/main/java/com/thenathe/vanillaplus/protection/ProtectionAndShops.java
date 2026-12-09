package com.thenathe.vanillaplus.protection;

import com.thenathe.vanillaplus.config.FeatureSwitches;
import com.thenathe.vanillaplus.config.ServerConfig;
import com.thenathe.vanillaplus.protection.claim.ProtectionHandler;
import com.thenathe.vanillaplus.protection.command.PreciousStonesCommands;
import com.thenathe.vanillaplus.protection.command.ShopCommands;
import com.thenathe.vanillaplus.protection.config.ConfigManager;
import com.thenathe.vanillaplus.protection.config.DebugSettings;
import com.thenathe.vanillaplus.protection.field.FieldStore;
import com.thenathe.vanillaplus.protection.storage.MetadataDatabase;
import com.thenathe.vanillaplus.shop.ShopClusters;
import com.thenathe.vanillaplus.shop.ShopPlayers;
import com.thenathe.vanillaplus.shop.ShopService;
import com.thenathe.vanillaplus.shop.ShopSignColors;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Protection fields and sign shops, merged from Vanilla Friendly Protection and Shop (mod id
 * {@code preciousstones}). Claims, shops, locks and clusters stay in the world's
 * {@code data/protection-shop.sqlite}, permission nodes keep their {@code preciousstones.} names, and issued
 * stones keep their custom data, so worlds from the standalone mod load unchanged.
 *
 * <p>The two halves have separate switches. A switched-off half keeps its saved data but stops acting: its
 * claims or shops protect nothing, nothing new is created and its commands are hidden. Block changes made
 * while it is off are not tracked, so a stone or sign broken then stays registered until an owner or
 * operator removes it after switching back on.
 */
public final class ProtectionAndShops {
	public static final String MOD_ID = "preciousstones";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
	public static final ConfigManager CONFIG = new ConfigManager();
	public static final DebugSettings DEBUG = new DebugSettings(() -> CONFIG.config().debug, () -> CONFIG.config().debugForOps);
	public static final MetadataDatabase DATABASE = new MetadataDatabase();
	public static final FieldStore FIELDS = new FieldStore();
	private static final String DATABASE_FILE = "protection-shop.sqlite";
	private static boolean started;

	private ProtectionAndShops() {
	}

	public static boolean protectionEnabled() {
		return ServerConfig.get().protection;
	}

	public static boolean shopsEnabled() {
		return ServerConfig.get().shops;
	}

	public static void initialize() {
		CONFIG.load();
		FeatureSwitches.onSettingsChanged((server, before, after) -> CONFIG.load());
		FeatureSwitches.register("protection", config -> config.protection, ProtectionAndShops::switched);
		FeatureSwitches.register("shops", config -> config.shops, ProtectionAndShops::switched);
		PreciousStonesCommands.register();
		ShopCommands.register();
		ShopService.register();
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> ShopPlayers.remember(handler.player));
		ProtectionHandler.register();
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			// A world that never used either half gets no database until one is switched on.
			if (protectionEnabled() || shopsEnabled() || Files.exists(databaseFile(server))) start(server);
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			if (started) FIELDS.save();
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			FIELDS.clear();
			ShopService.clear();
			ShopPlayers.clear();
			ProtectionHandler.clearRuntimeState();
			DEBUG.clear();
			if (started) DATABASE.close();
			started = false;
		});
	}

	private static Path databaseFile(final MinecraftServer server) {
		return server.getWorldPath(LevelResource.DATA).resolve(DATABASE_FILE);
	}

	private static void start(final MinecraftServer server) {
		DATABASE.open(databaseFile(server));
		started = true;
		FIELDS.load(server);
		ShopService.STORE.load(server);
		ShopPlayers.load(server);
		ShopSignColors.loaded(server);
	}

	private static void switched(final MinecraftServer server, final boolean on) {
		if (!on) return;
		if (!started) {
			start(server);
			return;
		}
		// Chests may have been added or broken while shops were off; clusters are measured again and loaded
		// shop signs get their colors back.
		if (shopsEnabled()) {
			for (var level : server.getAllLevels()) ShopClusters.changed(level, BlockPos.ZERO);
			ShopSignColors.loaded(server);
		}
	}
}
