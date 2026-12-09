package com.thenathe.vanillaplus.protection.claim;

import com.thenathe.vanillaplus.protection.ProtectionAndShops;
import com.thenathe.vanillaplus.protection.field.FieldBounds;
import com.thenathe.vanillaplus.protection.field.ProtectionField;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class VisualizationManager {
	private static final Map<VisualizationKey, Long> ACTIVE = new HashMap<>();

	private VisualizationManager() {
	}

	public static void show(final ServerPlayer player, final ProtectionField field) {
		long duration = Math.max(1, ProtectionAndShops.CONFIG.config().visualizationSeconds) * 20L;
		ACTIVE.put(new VisualizationKey(player.getUUID(), field.id), player.level().getGameTime() + duration);
		sendOutline(player, field);
	}

	public static void tick(final MinecraftServer server) {
		ACTIVE.entrySet().removeIf(entry -> {
			ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey().playerId);
			ProtectionField field = ProtectionAndShops.FIELDS.byId(entry.getKey().fieldId);
			if (player == null || field == null || player.level().getGameTime() > entry.getValue()) return true;
			if (player.level().getGameTime() % 10L == 0L) sendOutline(player, field);
			return false;
		});
	}

	public static void clear() {
		ACTIVE.clear();
	}

	private static void sendOutline(final ServerPlayer player, final ProtectionField field) {
		if (!FieldService.dimension(player.level()).equals(field.dimension)) return;
		ServerLevel level = player.level();
		FieldBounds b = field.bounds();
		int longest = Math.max(Math.max(b.maxX() - b.minX(), b.maxY() - b.minY()), b.maxZ() - b.minZ());
		int step = Math.max(1, longest / 32);

		for (int x = b.minX(); x <= b.maxX(); x += step) {
			point(level, player, x, b.minY(), b.minZ()); point(level, player, x, b.minY(), b.maxZ());
			point(level, player, x, b.maxY(), b.minZ()); point(level, player, x, b.maxY(), b.maxZ());
		}
		for (int y = b.minY(); y <= b.maxY(); y += step) {
			point(level, player, b.minX(), y, b.minZ()); point(level, player, b.minX(), y, b.maxZ());
			point(level, player, b.maxX(), y, b.minZ()); point(level, player, b.maxX(), y, b.maxZ());
		}
		for (int z = b.minZ(); z <= b.maxZ(); z += step) {
			point(level, player, b.minX(), b.minY(), z); point(level, player, b.minX(), b.maxY(), z);
			point(level, player, b.maxX(), b.minY(), z); point(level, player, b.maxX(), b.maxY(), z);
		}
	}

	private static void point(final ServerLevel level, final ServerPlayer player, final int x, final int y, final int z) {
		level.sendParticles(player, ParticleTypes.END_ROD, ProtectionAndShops.CONFIG.config().visualizationLongDistance,
			true, x + 0.5D, y + 0.5D, z + 0.5D, 1, 0, 0, 0, 0);
	}

	private record VisualizationKey(UUID playerId, UUID fieldId) {
	}
}
