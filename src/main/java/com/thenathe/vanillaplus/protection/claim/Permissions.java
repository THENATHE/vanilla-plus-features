package com.thenathe.vanillaplus.protection.claim;

import net.fabricmc.fabric.api.permission.v1.PermissionContext;
import net.fabricmc.fabric.api.permission.v1.PermissionContextOwner;
import net.fabricmc.fabric.api.permission.v1.PermissionPredicates;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionLevel;

import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

public final class Permissions {
	private Permissions() {
	}

	public static boolean bypass(final ServerPlayer player) {
		return check(player, "bypass", PermissionLevel.ADMINS);
	}

	public static boolean admin(final ServerPlayer player) {
		return check(player, "admin", PermissionLevel.ADMINS);
	}

	public static boolean create(final ServerPlayer player) {
		return check(player, "create", true);
	}

	public static boolean useCommands(final ServerPlayer player) {
		return check(player, "command.use", true);
	}

	/**
	 * A command requirement for Minecraft 26.4, which only accepts permission predicates it recognizes.
	 * Fabric's custom predicate still sees the command source's entity: players are checked with
	 * {@code playerCheck}, and every other source (console, command blocks) gets {@code otherSources}.
	 */
	public static <T extends PermissionContextOwner> Predicate<T> commandRequirement(
		final Predicate<ServerPlayer> playerCheck,
		final boolean otherSources
	) {
		return commandRequirement(() -> true, playerCheck, otherSources);
	}

	/** As above, and the whole command is hidden from everyone while {@code feature} is switched off. */
	public static <T extends PermissionContextOwner> Predicate<T> commandRequirement(
		final BooleanSupplier feature,
		final Predicate<ServerPlayer> playerCheck,
		final boolean otherSources
	) {
		return PermissionPredicates.custom(context -> feature.getAsBoolean()
			&& (context.orElse(PermissionContext.ENTITY, null) instanceof ServerPlayer player
				? playerCheck.test(player)
				: otherSources), otherSources);
	}

	public static boolean checkRequired(final ServerPlayer player, final String permission) {
		if (permission == null || permission.isBlank()) return true;
		String normalized = permission.trim();
		Identifier identifier;
		if (normalized.contains(":")) {
			identifier = Identifier.tryParse(normalized);
		} else {
			int separator = normalized.indexOf('.');
			identifier = separator > 0
				? Identifier.tryBuild(normalized.substring(0, separator), normalized.substring(separator + 1))
				: Identifier.tryBuild("preciousstones", normalized);
		}
		if (identifier == null) return false;
		return ((PermissionContextOwner) player).checkPermission(
			identifier,
			false
		);
	}

	private static boolean check(final ServerPlayer player, final String path, final boolean fallback) {
		return ((PermissionContextOwner) player).checkPermission(
			Identifier.fromNamespaceAndPath("preciousstones", path),
			fallback
		);
	}

	private static boolean check(final ServerPlayer player, final String path, final PermissionLevel fallback) {
		return ((PermissionContextOwner) player).checkPermission(
			Identifier.fromNamespaceAndPath("preciousstones", path),
			fallback
		);
	}
}
