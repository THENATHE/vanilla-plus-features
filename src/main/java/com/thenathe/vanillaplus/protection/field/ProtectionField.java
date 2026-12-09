package com.thenathe.vanillaplus.protection.field;

import com.thenathe.vanillaplus.protection.config.FieldDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public final class ProtectionField {
	public UUID id;
	public String typeId;
	public String dimension;
	public int anchorX;
	public int anchorY;
	public int anchorZ;
	public int minX;
	public int minY;
	public int minZ;
	public int maxX;
	public int maxY;
	public int maxZ;
	public boolean baseGeometryInitialized;
	public int baseMinX;
	public int baseMinY;
	public int baseMinZ;
	public int baseMaxX;
	public int baseMaxY;
	public int baseMaxZ;
	public int radiusIncreasePerAdditionalStone;
	public String stoneBlockId;
	public int worldMinY = Integer.MIN_VALUE;
	public int worldMaxY = Integer.MAX_VALUE;
	public UUID ownerId;
	public String ownerName;
	public String customName;
	public long createdAt;
	public boolean enabled = true;
	/** Private entry message for each player entering this claim. */
	public boolean announce = false;
	public String announcementPrefix = "";
	/** Claim container permissions may open signed chests; never grants break or sign-edit access. */
	public boolean containerAccessOpensLocks = false;
	public long volumeLimit;
	/** Legacy schema-v2 data, consumed and cleared during migration. */
	public Map<UUID, String> trustedPlayers;
	public Map<UUID, PlayerAccess> allowedPlayers = new LinkedHashMap<>();
	public Map<String, Boolean> flagOverrides = new LinkedHashMap<>();
	public List<SnitchEntry> snitchEntries = new ArrayList<>();
	public List<FieldStone> stones = new ArrayList<>();

	public ProtectionField() {
	}

	public static ProtectionField create(
		final ServerLevel level,
		final BlockPos anchor,
		final FieldDefinition definition,
		final UUID ownerId,
		final String ownerName
	) {
		ProtectionField field = new ProtectionField();
		field.id = UUID.randomUUID();
		field.typeId = definition.normalizedId();
		field.dimension = level.dimension().identifier().toString();
		field.anchorX = anchor.getX();
		field.anchorY = anchor.getY();
		field.anchorZ = anchor.getZ();
		field.stones.add(FieldStone.create(anchor, definition, false));
		field.worldMinY = level.getMinY();
		field.worldMaxY = level.getMaxY() - 1;
		field.radiusIncreasePerAdditionalStone = Math.max(0, definition.radiusIncreasePerAdditionalStone);
		field.stoneBlockId = definition.block;
		field.ownerId = ownerId;
		field.ownerName = ownerName;
		field.customName = definition.title;
		field.createdAt = Instant.now().toEpochMilli();

		int radius = definition.radius;
		field.minX = anchor.getX() - radius;
		field.maxX = anchor.getX() + radius;
		field.minZ = anchor.getZ() - radius;
		field.maxZ = anchor.getZ() + radius;
		if (definition.fullHeight) {
			field.minY = level.getMinY();
			field.maxY = level.getMaxY() - 1;
		} else {
			int height = Math.max(1, definition.effectiveHeight());
			field.minY = anchor.getY() - height / 2;
			field.maxY = field.minY + height - 1;
		}
		field.minY = Math.max(field.worldMinY, field.minY);
		field.maxY = Math.min(field.worldMaxY, field.maxY);
		field.captureBaseGeometry();
		field.volumeLimit = field.bounds().volume();

		for (String flag : definition.disabledByDefault) {
			field.flagOverrides.put(flag, false);
		}
		return field;
	}

	public BlockPos anchor() {
		return new BlockPos(anchorX, anchorY, anchorZ);
	}

	public FieldBounds bounds() {
		return new FieldBounds(minX, minY, minZ, maxX, maxY, maxZ);
	}

	/** Legacy uniform-stone preview; actual edits use boundsForStones. */
	public FieldBounds boundsForStoneCount(final int stoneCount) {
		long extra = (long) Math.max(0, stoneCount - 1) * Math.max(0, radiusIncreasePerAdditionalStone);
		return expandedBounds(extra, 0);
	}

	/** The oldest surviving stone carries the original base claim instead of an expansion bonus. */
	public FieldBounds boundsForStones(final List<FieldStone> members) {
		long horizontal = 0;
		long vertical = 0;
		for (int i = 1; i < members.size(); i++) {
			FieldStone stone = members.get(i);
			horizontal += stone.expansionInitialized ? Math.max(0, stone.horizontalExpansion) : Math.max(0, radiusIncreasePerAdditionalStone);
			vertical += stone.expansionInitialized ? Math.max(0, stone.verticalExpansion) : 0;
		}
		return expandedBounds(horizontal, vertical);
	}

	private FieldBounds expandedBounds(final long horizontal, final long vertical) {
		return new FieldBounds(
			clamp((long) baseMinX - horizontal), Math.max(worldMinY, clamp((long) baseMinY - vertical)), clamp((long) baseMinZ - horizontal),
			clamp((long) baseMaxX + horizontal), Math.min(worldMaxY, clamp((long) baseMaxY + vertical)), clamp((long) baseMaxZ + horizontal)
		);
	}

	public FieldStone stoneAt(final BlockPos pos) {
		return stones.stream().filter(stone -> stone.pos().equals(pos)).findFirst().orElse(null);
	}

	public String stoneBlockId(final FieldStone stone) {
		return stone.blockId == null || stone.blockId.isBlank() ? stoneBlockId : stone.blockId;
	}

	/** Retains existing uniform claim geometry while making future edits independent of configuration changes. */
	public void initializeStoneMetadata() {
		if (!baseGeometryInitialized) {
			long horizontal = (long) Math.max(0, stones.size() - 1) * Math.max(0, radiusIncreasePerAdditionalStone);
			baseMinX = clamp((long) minX + horizontal);
			baseMaxX = clamp((long) maxX - horizontal);
			baseMinY = minY;
			baseMaxY = maxY;
			baseMinZ = clamp((long) minZ + horizontal);
			baseMaxZ = clamp((long) maxZ - horizontal);
			baseGeometryInitialized = true;
		}
		for (FieldStone stone : stones) {
			if (stone.blockId == null || stone.blockId.isBlank()) stone.blockId = stoneBlockId;
			if (stone.typeId == null || stone.typeId.isBlank()) stone.typeId = typeId;
			if (!stone.expansionInitialized) {
				stone.horizontalExpansion = Math.max(0, radiusIncreasePerAdditionalStone);
				stone.verticalExpansion = 0;
				stone.expansionInitialized = true;
			}
		}
	}

	public void captureBaseGeometry() {
		baseMinX = minX;
		baseMinY = minY;
		baseMinZ = minZ;
		baseMaxX = maxX;
		baseMaxY = maxY;
		baseMaxZ = maxZ;
		baseGeometryInitialized = true;
	}

	public boolean hasStone(final BlockPos pos) {
		return stones.stream().anyMatch(stone -> stone.x == pos.getX() && stone.y == pos.getY() && stone.z == pos.getZ());
	}

	public int effectiveHorizontalRadius() {
		return Math.max(Math.max(anchorX - minX, maxX - anchorX), Math.max(anchorZ - minZ, maxZ - anchorZ));
	}

	private static int clamp(final long value) {
		return (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, value));
	}

	public boolean contains(final BlockPos pos) {
		return bounds().contains(pos);
	}

	public boolean contains(final double x, final double y, final double z) {
		return bounds().contains(x, y, z);
	}

	public boolean isOwner(final UUID playerId) {
		return ownerId != null && ownerId.equals(playerId);
	}

	public boolean isTrusted(final UUID playerId) {
		return hasAccess(playerId, AccessLevel.ALL);
	}

	public boolean hasAccess(final UUID playerId, final AccessLevel level) {
		if (isOwner(playerId)) return true;
		PlayerAccess access = allowedPlayers == null ? null : allowedPlayers.get(playerId);
		return access != null && access.has(level);
	}

	public boolean allowsLockedChest(final UUID playerId, final boolean containerProtectionEnabled) {
		return enabled && containerAccessOpensLocks
			&& (!containerProtectionEnabled || hasAccess(playerId, AccessLevel.CONTAINERS));
	}

	public boolean hasAnyAccess(final UUID playerId) {
		return isOwner(playerId) || allowedPlayers != null && allowedPlayers.containsKey(playerId);
	}

	public boolean grantAccess(final UUID playerId, final String playerName, final AccessLevel level) {
		if (allowedPlayers == null) allowedPlayers = new LinkedHashMap<>();
		PlayerAccess access = allowedPlayers.computeIfAbsent(playerId, ignored -> new PlayerAccess());
		boolean renamed = !Objects.equals(access.playerName, playerName);
		access.playerName = playerName;
		return access.grant(level) || renamed;
	}

	public boolean revokeAccess(final UUID playerId, final AccessLevel level) {
		if (allowedPlayers == null) return false;
		PlayerAccess access = allowedPlayers.get(playerId);
		if (access == null || !access.revoke(level)) return false;
		if (access.isEmpty()) allowedPlayers.remove(playerId);
		return true;
	}

	public boolean revokeAllAccess(final UUID playerId) {
		return allowedPlayers != null && allowedPlayers.remove(playerId) != null;
	}

	public List<String> accessList() {
		if (allowedPlayers == null) return List.of();
		return allowedPlayers.values().stream().map(PlayerAccess::display).toList();
	}

	public String displayName(final FieldDefinition definition) {
		if (customName != null && !customName.isBlank()) {
			return customName;
		}
		return definition == null ? typeId : definition.title;
	}
}
