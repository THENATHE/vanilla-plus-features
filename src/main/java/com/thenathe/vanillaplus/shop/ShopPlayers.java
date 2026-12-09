package com.thenathe.vanillaplus.shop;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Local known-player lookup; sign edits never trigger authentication-network lookups. */
public final class ShopPlayers {
	private static final Map<UUID, NameAndId> KNOWN = new HashMap<>();

	private ShopPlayers() { }

	public static void load(final MinecraftServer server) {
		clear();
		Path cache = server.getServerDirectory().resolve("usercache.json");
		if (Files.isRegularFile(cache)) {
			try (Reader reader = Files.newBufferedReader(cache, StandardCharsets.UTF_8)) {
				for (NameAndId profile : readCache(reader)) KNOWN.put(profile.id(), profile);
			} catch (IOException | RuntimeException ex) {
				if (com.thenathe.vanillaplus.protection.ProtectionAndShops.DEBUG.consoleEnabled())
                    LoggerFactory.getLogger("preciousstones").warn("[Shop] Could not read the known-player cache; players can be assigned after joining.", ex);
                else LoggerFactory.getLogger("preciousstones").warn("[Shop] Could not read the known-player cache; players can be assigned after joining. Enable debug for details.");
			}
		}
		for (ServerPlayer player : server.getPlayerList().getPlayers()) remember(player);
	}

	public static void remember(final ServerPlayer player) {
		NameAndId profile = player.nameAndId();
		// A connected identity is authoritative over a stale cache entry for a reassigned username.
		KNOWN.values().removeIf(known -> known.name().equalsIgnoreCase(profile.name()) && !known.id().equals(profile.id()));
		KNOWN.put(profile.id(), profile);
	}

	public static void clear() { KNOWN.clear(); }

	/** Exact local lookup for commands; never initiates a network profile lookup. */
	public static NameAndId resolveExact(final ServerPlayer viewer, final String name) {
		remember(viewer);
		for (ServerPlayer player : viewer.level().getServer().getPlayerList().getPlayers()) remember(player);
		return KNOWN.values().stream().filter(profile -> profile.name().equalsIgnoreCase(name)).findFirst().orElse(null);
	}

	public static NameAndId resolve(final ServerPlayer creator, final String text) {
		remember(creator);
		// Include all connected players even if called before the join callback has run.
		for (ServerPlayer player : creator.level().getServer().getPlayerList().getPlayers()) remember(player);
		if (text == null || text.isBlank()) return creator.nameAndId();
		return resolveKnown(KNOWN.values(), text);
	}

	static List<NameAndId> readCache(final Reader reader) {
		Map<UUID, NameAndId> result = new HashMap<>();
		for (JsonElement entry : JsonParser.parseReader(reader).getAsJsonArray()) {
			try {
				NameAndId profile = NameAndId.fromJson(entry.getAsJsonObject());
				if (profile != null && profile.id() != null && profile.name() != null && profile.name().matches("[A-Za-z0-9_]{1,16}")) {
					// Vanilla cache stores most recently seen profiles first; retain the latest known name per UUID.
					result.putIfAbsent(profile.id(), profile);
				}
			} catch (RuntimeException ignored) {
				// One corrupt entry must not discard other valid locally known identities.
			}
		}
		return List.copyOf(result.values());
	}

	static NameAndId resolveKnown(final Collection<NameAndId> profiles, final String text) {
		String name = text.strip().toLowerCase(Locale.ROOT);
		if (!name.matches("[a-z0-9_]{1,16}")) throw new IllegalArgumentException("Use a player's name on the owner line.");
		List<NameAndId> exact = profiles.stream().filter(profile -> profile.name().equalsIgnoreCase(name)).toList();
		if (exact.size() == 1) return exact.getFirst();
		if (exact.size() > 1) throw new IllegalArgumentException("That player name is ambiguous; ask the intended player to join.");
		if (name.length() < 3) throw new IllegalArgumentException("Type at least three letters of the player's name.");
		List<NameAndId> prefix = profiles.stream().filter(profile -> profile.name().toLowerCase(Locale.ROOT).startsWith(name))
			.sorted(java.util.Comparator.comparing(NameAndId::name)).toList();
		if (prefix.size() == 1) return prefix.getFirst();
		if (prefix.size() > 1) throw new IllegalArgumentException("That player name is ambiguous; type more of it ("
			+ prefix.get(0).name() + " or " + prefix.get(1).name() + ").");
		throw new IllegalArgumentException("No known player matches '" + text.strip() + "'. They must join the server first.");
	}
}
