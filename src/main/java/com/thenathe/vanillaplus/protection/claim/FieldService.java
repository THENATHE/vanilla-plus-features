package com.thenathe.vanillaplus.protection.claim;

import com.thenathe.vanillaplus.protection.ProtectionAndShops;
import com.thenathe.vanillaplus.protection.config.FieldDefinition;
import com.thenathe.vanillaplus.protection.field.AccessLevel;
import com.thenathe.vanillaplus.protection.field.FieldBounds;
import com.thenathe.vanillaplus.protection.field.FieldStone;
import com.thenathe.vanillaplus.protection.field.ProtectionField;
import com.thenathe.vanillaplus.protection.field.SnitchEntry;
import com.thenathe.vanillaplus.protection.field.StoneItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

public final class FieldService {
	private FieldService() {
	}

	public static String dimension(final ServerLevel level) {
		return level.dimension().identifier().toString();
	}

	public static FieldDefinition activationDefinition(final ServerPlayer player, final ItemStack stack) {
		if (!ProtectionAndShops.protectionEnabled() || !(stack.getItem() instanceof BlockItem blockItem)) return null;
		FieldDefinition definition = ProtectionAndShops.CONFIG.byBlock(blockItem.getBlock());
		if (definition == null || !ProtectionAndShops.FIELDS.placementEnabled(player.getUUID())) return null;
		if (definition.requireSneaking && !player.isShiftKeyDown()) return null;
		String issuedType = StoneItems.fieldId(stack);
		if (definition.requireIssuedStone && !definition.normalizedId().equals(issuedType)) return null;
		if (!issuedType.isEmpty() && !definition.normalizedId().equals(issuedType)) return null;
		return definition;
	}

	public static CreationCheck checkCreation(
		final ServerPlayer player,
		final ServerLevel level,
		final BlockPos anchor,
		final FieldDefinition definition
	) {
		if (!ProtectionAndShops.FIELDS.writable()) {
			return CreationCheck.denied("Claim data uses a newer schema; update the mod before creating fields.");
		}
		if (!Permissions.create(player)) return CreationCheck.denied("You do not have permission to create fields.");
		if (ProtectionAndShops.CONFIG.config().disabledDimensions.contains(dimension(level))) {
			return CreationCheck.denied("Fields are disabled in this dimension.");
		}
		if (!Permissions.checkRequired(player, definition.requiredPermission)) {
			return CreationCheck.denied("You do not have this field type's required permission.");
		}

		Set<ProtectionField> touching = new LinkedHashSet<>();
		for (Direction direction : Direction.values()) {
			ProtectionField field = ProtectionAndShops.FIELDS.atStone(dimension(level), anchor.relative(direction));
			if (field != null) touching.add(field);
		}
		if (!touching.isEmpty()) {
			if (touching.size() > 1) {
				return CreationCheck.denied("That stone touches more than one claim and cannot join either.", new ArrayList<>(touching));
			}
			ProtectionField field = touching.iterator().next();
			if (!field.isOwner(player.getUUID()) && !Permissions.admin(player)) {
				return CreationCheck.denied("Only " + field.ownerName + " can expand that claim.", List.of(field));
			}
			boolean vertical = field.hasStone(anchor.above()) || field.hasStone(anchor.below());
			FieldStone contribution = FieldStone.create(anchor, definition, vertical);
			List<FieldStone> proposedStones = new ArrayList<>(field.stones);
			proposedStones.add(contribution);
			FieldBounds expanded = field.boundsForStones(proposedStones);
			if (!expanded.contains(anchor)) {
				return CreationCheck.denied("That stone would sit outside the expanded claim boundary.", List.of(field));
			}
			List<ProtectionField> conflicts = ProtectionAndShops.FIELDS.intersecting(field.dimension, expanded).stream()
				.filter(existing -> !existing.id.equals(field.id))
				.toList();
			if (!conflicts.isEmpty()) {
				ProtectionField blocker = conflicts.getFirst();
				return CreationCheck.denied("Expanding this claim would overlap "
					+ blocker.displayName(ProtectionAndShops.CONFIG.byId(blocker.typeId)) + ", owned by " + blocker.ownerName + ".", conflicts);
			}
			return CreationCheck.expansion(field, contribution, expanded);
		}

		if (definition.maxPerPlayer > 0
			&& ProtectionAndShops.FIELDS.countOwned(player.getUUID(), definition.normalizedId()) >= definition.maxPerPlayer
			&& !Permissions.bypass(player)) {
			return CreationCheck.denied("You have reached the limit for " + definition.title + " fields.");
		}

		ProtectionField candidate = ProtectionField.create(
			level, anchor, definition, player.getUUID(), player.getGameProfile().name()
		);
		List<ProtectionField> intersections = ProtectionAndShops.FIELDS.intersecting(dimension(level), candidate.bounds());
		if (!intersections.isEmpty()) {
			ProtectionField blocker = intersections.getFirst();
			return CreationCheck.denied("That claim would overlap "
				+ blocker.displayName(ProtectionAndShops.CONFIG.byId(blocker.typeId)) + ", owned by " + blocker.ownerName + ".", intersections);
		}

		return CreationCheck.creation(candidate);
	}

	public static ProtectionField commit(final ServerPlayer player, final CreationCheck check) {
		ProtectionField field;
		if (check.expandingField != null) {
			field = check.expandingField;
			List<FieldStone> stones = new ArrayList<>(field.stones);
			stones.add(check.placementContribution);
			ProtectionAndShops.FIELDS.updateStructure(field, stones, check.proposedBounds);
			player.sendSystemMessage(prefixed("Expanded " + field.displayName(ProtectionAndShops.CONFIG.byId(field.typeId))
				+ " to radius " + field.effectiveHorizontalRadius() + ", Y " + field.minY + " to " + field.maxY
				+ " with " + field.stones.size() + " stones."));
		} else {
			field = check.candidate;
			ProtectionAndShops.FIELDS.add(field);
			FieldDefinition definition = ProtectionAndShops.CONFIG.byId(field.typeId);
			player.sendSystemMessage(prefixed("Created " + field.displayName(definition) + "."));
		}
		debug(player, "Field ID: " + field.id + " | Bounds: " + field.minX + "," + field.minY + "," + field.minZ
			+ " to " + field.maxX + "," + field.maxY + "," + field.maxZ);
		if (ProtectionAndShops.CONFIG.config().autoVisualizeOnCreate) VisualizationManager.show(player, field);
		return field;
	}

	public static void notifyDeniedCreation(final ServerPlayer player, final CreationCheck check) {
		player.sendSystemMessage(prefixed(check.error));
		if (ProtectionAndShops.CONFIG.config().autoVisualizeOnConflict) {
			for (ProtectionField conflict : check.conflicts) VisualizationManager.show(player, conflict);
		}
	}

	public static ProtectionField effectiveField(final ServerLevel level, final BlockPos pos, final FieldFlag flag) {
		List<ProtectionField> fields = protectingFields(level, pos, flag);
		return fields.isEmpty() ? null : fields.getFirst();
	}

	public static List<ProtectionField> protectingFields(final ServerLevel level, final BlockPos pos, final FieldFlag flag) {
		return ProtectionAndShops.FIELDS.at(dimension(level), pos).stream()
			.filter(field -> {
				FieldDefinition definition = ProtectionAndShops.CONFIG.byId(field.typeId);
				return definition != null && enabled(field, definition, flag);
			})
			.toList();
	}

	public static boolean canRemoveStone(final ProtectionField field, final BlockPos removed) {
		Set<BlockPos> remaining = new HashSet<>();
		for (FieldStone stone : field.stones) {
			BlockPos pos = stone.pos();
			if (!pos.equals(removed)) remaining.add(pos);
		}
		if (remaining.isEmpty()) return true;
		FieldBounds shrunken = field.boundsForStones(field.stones.stream().filter(stone -> !stone.pos().equals(removed)).toList());
		if (remaining.stream().anyMatch(pos -> !shrunken.contains(pos))) return false;
		if (remaining.size() == 1) return true;

		Set<BlockPos> visited = new HashSet<>();
		ArrayDeque<BlockPos> queue = new ArrayDeque<>();
		queue.add(remaining.iterator().next());
		while (!queue.isEmpty()) {
			BlockPos current = queue.removeFirst();
			if (!visited.add(current)) continue;
			for (Direction direction : Direction.values()) {
				BlockPos neighbor = current.relative(direction);
				if (remaining.contains(neighbor) && !visited.contains(neighbor)) queue.addLast(neighbor);
			}
		}
		return visited.size() == remaining.size();
	}

	public static boolean removeStone(final ServerPlayer player, final ProtectionField field, final BlockPos removed) {
		List<FieldStone> remaining = field.stones.stream().filter(stone -> !stone.pos().equals(removed)).toList();
		if (remaining.isEmpty()) {
			ProtectionAndShops.FIELDS.remove(field.id);
			player.sendSystemMessage(prefixed("Removed " + field.displayName(ProtectionAndShops.CONFIG.byId(field.typeId)) + "."));
			return true;
		}
		ProtectionAndShops.FIELDS.updateStructure(field, remaining, field.boundsForStones(remaining));
		player.sendSystemMessage(prefixed("Shrank " + field.displayName(ProtectionAndShops.CONFIG.byId(field.typeId))
			+ " to radius " + field.effectiveHorizontalRadius() + ", Y " + field.minY + " to " + field.maxY
				+ " with " + field.stones.size() + " stones."));
		VisualizationManager.show(player, field);
		return false;
	}

	public static List<ProtectionField> fieldsAt(final ServerLevel level, final double x, final double y, final double z) {
		return ProtectionAndShops.FIELDS.at(dimension(level), x, y, z);
	}

	public static boolean enabled(final ProtectionField field, final FieldDefinition definition, final FieldFlag flag) {
		if (!field.enabled || !flag.configured(definition)) return false;
		return field.flagOverrides.getOrDefault(flag.configName(), true);
	}

	public static boolean isAuthorized(final ServerPlayer player, final ProtectionField field) {
		return Permissions.bypass(player) || field.isTrusted(player.getUUID());
	}

	public static boolean isAuthorized(final ServerPlayer player, final ProtectionField field, final AccessLevel level) {
		return Permissions.bypass(player) || field.hasAccess(player.getUUID(), level);
	}

	/** Inherits only normal container access, without operator protection bypass. */
	public static boolean claimAllowsLockedChest(final ServerPlayer player, final ServerLevel level, final BlockPos pos) {
		boolean inherited = false;
		for (ProtectionField field : ProtectionAndShops.FIELDS.at(dimension(level), pos)) {
			FieldDefinition definition = ProtectionAndShops.CONFIG.byId(field.typeId);
			if (!field.enabled || definition == null) continue;
			boolean protectedContainers = enabled(field, definition, FieldFlag.PROTECT_CONTAINERS);
			if (protectedContainers && !field.hasAccess(player.getUUID(), AccessLevel.CONTAINERS)) return false;
			if (field.allowsLockedChest(player.getUUID(), protectedContainers)) inherited = true;
		}
		return inherited;
	}

	public static void log(final ProtectionField field, final ServerPlayer player, final String action, final BlockPos pos) {
		FieldDefinition definition = ProtectionAndShops.CONFIG.byId(field.typeId);
		if (definition == null || !enabled(field, definition, FieldFlag.SNITCH) || field.isTrusted(player.getUUID())) return;
		appendLog(field, player, action, pos);
	}

	public static void log(
		final ProtectionField field,
		final ServerPlayer player,
		final String action,
		final BlockPos pos,
		final AccessLevel accessLevel
	) {
		FieldDefinition definition = ProtectionAndShops.CONFIG.byId(field.typeId);
		if (definition == null || !enabled(field, definition, FieldFlag.SNITCH)
			|| field.hasAccess(player.getUUID(), accessLevel)) return;
		appendLog(field, player, action, pos);
	}

	private static void appendLog(final ProtectionField field, final ServerPlayer player, final String action, final BlockPos pos) {
		field.snitchEntries.add(new SnitchEntry(
			Instant.now().toEpochMilli(), player.getUUID().toString(), player.getGameProfile().name(), action,
			pos.getX(), pos.getY(), pos.getZ()
		));
		int cap = Math.max(1, ProtectionAndShops.CONFIG.config().maxSnitchEntries);
		while (field.snitchEntries.size() > cap) field.snitchEntries.removeFirst();
		ProtectionAndShops.FIELDS.markDirty();
	}

	public static Component prefixed(final String text) {
		return Component.empty()
			.append(Component.literal(ProtectionAndShops.CONFIG.config().messagePrefix).withStyle(net.minecraft.ChatFormatting.AQUA))
			.append(Component.literal(text).withStyle(net.minecraft.ChatFormatting.GRAY));
	}

	public static Component entryAnnouncement(final ProtectionField field) {
		String prefix = field.announcementPrefix == null ? "" : field.announcementPrefix.strip();
		return prefixed((prefix.isEmpty() ? "" : prefix + " ")
			+ field.displayName(ProtectionAndShops.CONFIG.byId(field.typeId)));
	}

	public static boolean debugFor(final ServerPlayer player) {
		return ProtectionAndShops.DEBUG.opsEnabled()
			&& player.level().getServer().getPlayerList().isOp(new NameAndId(player.getGameProfile()));
	}

	public static void debug(final ServerPlayer player, final String text) {
		if (ProtectionAndShops.DEBUG.consoleEnabled()) {
			ProtectionAndShops.LOGGER.info("[Protection] {}: {}", player.getGameProfile().name(), text);
		}
		if (debugFor(player)) player.sendSystemMessage(prefixed(text));
	}

	public static String shortId(final UUID id) {
		return id.toString().substring(0, 8);
	}

	public static ProtectionField findByShortId(final String value) {
		String lower = value.toLowerCase(Locale.ROOT);
		return ProtectionAndShops.FIELDS.all().stream()
			.filter(field -> field.id.toString().startsWith(lower))
			.findFirst().orElse(null);
	}

	public record CreationCheck(
		boolean allowed,
		String error,
		ProtectionField candidate,
		ProtectionField expandingField,
		BlockPos placementStone,
		FieldStone placementContribution,
		FieldBounds proposedBounds,
		List<ProtectionField> conflicts
	) {
		public static CreationCheck denied(final String error) {
			return denied(error, List.of());
		}

		public static CreationCheck denied(final String error, final List<ProtectionField> conflicts) {
			return new CreationCheck(false, error, null, null, null, null, null, List.copyOf(conflicts));
		}

		public static CreationCheck creation(final ProtectionField candidate) {
			return new CreationCheck(true, "", candidate, null, candidate.anchor(), candidate.stones.getFirst(), candidate.bounds(), List.of());
		}

		public static CreationCheck expansion(final ProtectionField field, final FieldStone stone, final FieldBounds bounds) {
			return new CreationCheck(true, "", null, field, stone.pos(), stone, bounds, List.of());
		}
	}
}
