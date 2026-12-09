package com.thenathe.vanillaplus.protection.claim;

import com.thenathe.vanillaplus.protection.ProtectionAndShops;
import com.thenathe.vanillaplus.protection.field.ProtectionField;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Tracks claim entry for snitch logs and handles periodic persistence. */
public final class PlayerFieldTracker {
	private static final Map<UUID, Set<UUID>> PREVIOUS_FIELDS = new HashMap<>();
	private static long ticks;

	private PlayerFieldTracker() {
	}

	public static void tick(final MinecraftServer server) {
		ticks++;
		if (ticks % 100L == 0L) ProtectionAndShops.FIELDS.save();
		if (!ProtectionAndShops.protectionEnabled()) return;
		VisualizationManager.tick(server);
		Set<UUID> online = new HashSet<>();
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			online.add(player.getUUID());
			trackEntries(player);
		}
		PREVIOUS_FIELDS.keySet().removeIf(id -> !online.contains(id));
	}

	public static void clear() {
		PREVIOUS_FIELDS.clear();
		VisualizationManager.clear();
		ticks = 0L;
	}

	private static void trackEntries(final ServerPlayer player) {
		List<ProtectionField> current = FieldService.fieldsAt(player.level(), player.getX(), player.getY(), player.getZ());
		Set<UUID> previous = PREVIOUS_FIELDS.getOrDefault(player.getUUID(), Set.of());
		Set<UUID> currentIds = new HashSet<>();
		for (ProtectionField field : current) {
			currentIds.add(field.id);
			if (!previous.contains(field.id)) {
				if (field.enabled && field.announce) player.sendSystemMessage(FieldService.entryAnnouncement(field));
				if (!field.hasAnyAccess(player.getUUID())) FieldService.log(field, player, "entered", player.blockPosition());
			}
		}
		PREVIOUS_FIELDS.put(player.getUUID(), Set.copyOf(currentIds));
	}
}
