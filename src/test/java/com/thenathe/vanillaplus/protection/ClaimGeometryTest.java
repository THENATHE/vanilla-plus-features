package com.thenathe.vanillaplus.protection;

import com.google.gson.Gson;
import com.thenathe.vanillaplus.protection.field.FieldBounds;
import com.thenathe.vanillaplus.protection.config.FieldDefinition;
import com.thenathe.vanillaplus.protection.field.FieldStone;
import com.thenathe.vanillaplus.protection.field.AccessLevel;
import com.thenathe.vanillaplus.protection.field.ProtectionField;
import com.thenathe.vanillaplus.protection.claim.FieldService;
import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class ClaimGeometryTest {
	private ClaimGeometryTest() {
	}

	public static void main(final String[] args) {
		expandsFiveBlocksPerAdditionalStone();
		mixedStonesKeepIndependentContributions();
		verticalStonesExpandBothEndsWithoutHorizontalGrowth();
		verticalBoundsClampToWorldHeight();
		mixedContributionsSurvivePersistenceAndConfigChanges();
		legacyStonesKeepUniformGeometry();
		verticalConnectionsAndAnchorPromotionStaySound();
		rejectsAClusterSplittingRemoval();
		rejectsShrinkThatWouldStrandAStone();
		allowsConnectedEndpointRemoval();
		keepsAccessLevelsIndependent();
		fullAccessCanLoseOneLevel();
		removesEmptyAccessRecords();
		lockedChestInheritanceIsOptInAndPersists();
		lockedChestInheritanceRequiresContainerAccess();
	}

	private static void expandsFiveBlocksPerAdditionalStone() {
		ProtectionField field = field(10, 5, List.of(new BlockPos(0, 64, 0)));
		FieldBounds expanded = field.boundsForStoneCount(2);
		require(expanded.minX() == -15 && expanded.maxX() == 15, "two stones must create radius 15");
		require(expanded.minZ() == -15 && expanded.maxZ() == 15, "growth must expand both horizontal axes");
		require(expanded.minY() == 57 && expanded.maxY() == 71, "horizontal growth must not change height");
	}

	private static FieldStone contribution(final BlockPos pos, final String type, final String block, final int radius, final int growth, final boolean vertical) {
		FieldDefinition definition = new FieldDefinition();
		definition.id = type; definition.block = block; definition.radius = radius;
		definition.radiusIncreasePerAdditionalStone = growth;
		return FieldStone.create(pos, definition, vertical);
	}

	private static void mixedStonesKeepIndependentContributions() {
		ProtectionField field = field(10, 5, List.of(new BlockPos(0, 64, 0)));
		field.stones.add(contribution(new BlockPos(1, 64, 0), "small", "minecraft:gold_block", 4, 2, false));
		field.stones.add(contribution(new BlockPos(2, 64, 0), "large", "minecraft:emerald_block", 30, 15, false));
		FieldBounds bounds = field.boundsForStones(field.stones);
		require(bounds.minX() == -27 && bounds.maxX() == 27 && bounds.minZ() == -27 && bounds.maxZ() == 27,
			"mixed horizontal stones must contribute their own configured growth");
		require(bounds.minY() == 57 && bounds.maxY() == 71, "mixed horizontal growth must preserve base height");
		require(field.stoneBlockId(field.stones.get(1)).equals("minecraft:gold_block")
			&& field.stoneBlockId(field.stones.get(2)).equals("minecraft:emerald_block"), "mixed core identities must stay distinct");
	}

	private static void verticalStonesExpandBothEndsWithoutHorizontalGrowth() {
		ProtectionField field = field(10, 5, List.of(new BlockPos(0, 64, 0)));
		field.stones.add(contribution(new BlockPos(0, 65, 0), "small", "minecraft:gold_block", 4, 2, true));
		field.stones.add(contribution(new BlockPos(0, 63, 0), "large", "minecraft:emerald_block", 30, 15, true));
		FieldBounds bounds = field.boundsForStones(field.stones);
		require(bounds.minY() == 23 && bounds.maxY() == 105, "stacked mixed stones must add their full radii above and below");
		require(bounds.minX() == -10 && bounds.maxX() == 10 && bounds.minZ() == -10 && bounds.maxZ() == 10,
			"vertical contributions must not enlarge horizontal radius");
		field.stones.add(contribution(new BlockPos(1, 65, 0), "side", "minecraft:diamond_block", 10, 5, false));
		bounds = field.boundsForStones(field.stones);
		require(bounds.minY() == 23 && bounds.maxY() == 105 && bounds.maxX() == 15,
			"sideways stones at a higher level retain independent horizontal contribution");
	}

	private static void verticalBoundsClampToWorldHeight() {
		ProtectionField field = field(10, 5, List.of(new BlockPos(0, 64, 0)));
		field.worldMinY = -64; field.worldMaxY = 319;
		field.stones.add(contribution(new BlockPos(0, 65, 0), "tall", "minecraft:emerald_block", 1000, 500, true));
		FieldBounds bounds = field.boundsForStones(field.stones);
		require(bounds.minY() == -64 && bounds.maxY() == 319, "vertical expansions must respect both world build limits");
	}

	private static void mixedContributionsSurvivePersistenceAndConfigChanges() {
		ProtectionField field = field(10, 5, List.of(new BlockPos(0, 64, 0)));
		field.stones.add(contribution(new BlockPos(0, 65, 0), "high", "minecraft:emerald_block", 30, 15, true));
		field.stones.add(contribution(new BlockPos(1, 65, 0), "wide", "minecraft:gold_block", 4, 2, false));
		FieldBounds before = field.boundsForStones(field.stones);
		ProtectionField restored = new Gson().fromJson(new Gson().toJson(field), ProtectionField.class);
		restored.radiusIncreasePerAdditionalStone = 999;
		require(restored.boundsForStones(restored.stones).equals(before), "stored mixed bonuses must survive serialization and legacy growth config changes");
		require(restored.stones.get(1).typeId.equals("high") && restored.stones.get(1).verticalExpansion == 30
			&& restored.stones.get(1).horizontalExpansion == 0, "type and vertical orientation must persist");
	}

	private static void legacyStonesKeepUniformGeometry() {
		ProtectionField field = field(10, 5, List.of(new BlockPos(0, 64, 0), new BlockPos(1, 64, 0), new BlockPos(2, 64, 0)));
		field.typeId = "old"; field.stoneBlockId = "minecraft:diamond_block";
		FieldBounds before = field.boundsForStones(field.stones);
		field.initializeStoneMetadata();
		require(field.boundsForStones(field.stones).equals(before), "initializing old stone metadata must not alter uniform geometry");
		require(field.stones.stream().allMatch(stone -> stone.expansionInitialized && stone.horizontalExpansion == 5
			&& stone.verticalExpansion == 0 && stone.blockId.equals(field.stoneBlockId)), "old stones must retain their original block and horizontal bonuses");
	}

	private static void verticalConnectionsAndAnchorPromotionStaySound() {
		ProtectionField field = field(10, 5, List.of(new BlockPos(0, 64, 0)));
		field.stones.add(contribution(new BlockPos(0, 65, 0), "vertical", "minecraft:emerald_block", 30, 15, true));
		field.stones.add(contribution(new BlockPos(1, 65, 0), "horizontal", "minecraft:gold_block", 4, 2, false));
		require(!FieldService.canRemoveStone(field, new BlockPos(0, 65, 0)), "removing the corner of a vertical L must not leave diagonal-only connection");
		require(FieldService.canRemoveStone(field, new BlockPos(1, 65, 0)), "vertical face connections must permit safe endpoint removal");
		require(FieldService.canRemoveStone(field, new BlockPos(0, 64, 0)), "original base can be removed when surviving stones fit original geometry and remain connected");
		List<FieldStone> remaining = field.stones.subList(1, field.stones.size());
		FieldBounds shrunk = field.boundsForStones(remaining);
		require(shrunk.minY() == 57 && shrunk.maxY() == 71 && shrunk.maxX() == 12,
			"oldest survivor must carry original base instead of keeping a free vertical expansion");
		require(remaining.getFirst().verticalExpansion == 30, "base promotion must preserve saved orientation for inspection");
	}

	private static void rejectsAClusterSplittingRemoval() {
		ProtectionField field = field(10, 5, List.of(
			new BlockPos(0, 64, 0), new BlockPos(1, 64, 0), new BlockPos(2, 64, 0)
		));
		require(!FieldService.canRemoveStone(field, new BlockPos(1, 64, 0)), "middle-stone removal must not split a cluster");
	}

	private static void rejectsShrinkThatWouldStrandAStone() {
		ProtectionField field = field(1, 0, List.of(
			new BlockPos(0, 64, 0), new BlockPos(1, 64, 0), new BlockPos(2, 64, 0)
		));
		require(!FieldService.canRemoveStone(field, new BlockPos(0, 64, 0)), "shrink must not leave a member outside bounds");
	}

	private static void allowsConnectedEndpointRemoval() {
		ProtectionField field = field(10, 5, List.of(
			new BlockPos(0, 64, 0), new BlockPos(1, 64, 0), new BlockPos(2, 64, 0)
		));
		require(FieldService.canRemoveStone(field, new BlockPos(2, 64, 0)), "a safe endpoint must be removable");
	}

	private static void keepsAccessLevelsIndependent() {
		ProtectionField field = field(10, 5, List.of(new BlockPos(0, 64, 0)));
		UUID player = UUID.randomUUID();
		field.grantAccess(player, "Builder", AccessLevel.BUILD);
		field.grantAccess(player, "Builder", AccessLevel.CONTAINERS);
		require(field.hasAccess(player, AccessLevel.BUILD), "build grant must allow building");
		require(field.hasAccess(player, AccessLevel.CONTAINERS), "container grant must accumulate");
		require(!field.hasAccess(player, AccessLevel.USE), "ungranted use access must remain denied");
	}

	private static void fullAccessCanLoseOneLevel() {
		ProtectionField field = field(10, 5, List.of(new BlockPos(0, 64, 0)));
		UUID player = UUID.randomUUID();
		field.grantAccess(player, "FormerBuilder", AccessLevel.ALL);
		require(field.hasAccess(player, AccessLevel.BUILD), "all must include build");
		require(field.revokeAccess(player, AccessLevel.BUILD), "removing one level from all must change access");
		require(!field.hasAccess(player, AccessLevel.BUILD), "removed build level must stay denied");
		require(field.hasAccess(player, AccessLevel.USE), "other levels must remain after removing build from all");
		require(field.hasAccess(player, AccessLevel.ENTITIES), "entity access must remain after removing build from all");
		require(field.hasAccess(player, AccessLevel.PVP), "PvP access must remain after removing only build");
		require(!field.isTrusted(player), "missing one concrete level must not count as full access");
		field.grantAccess(player, "FormerBuilder", AccessLevel.BUILD);
		require(field.isTrusted(player), "restoring every concrete level must restore full access");
	}

	private static void removesEmptyAccessRecords() {
		ProtectionField field = field(10, 5, List.of(new BlockPos(0, 64, 0)));
		UUID player = UUID.randomUUID();
		field.grantAccess(player, "Visitor", AccessLevel.DOORS);
		require(field.revokeAccess(player, AccessLevel.DOORS), "granted level must be removable");
		require(!field.hasAnyAccess(player), "removing the final level must remove the player record");
	}

	private static void lockedChestInheritanceIsOptInAndPersists() {
		Gson gson = new Gson();
		ProtectionField field = gson.fromJson("{}", ProtectionField.class);
		UUID visitor = UUID.randomUUID();
		field.ownerId = UUID.randomUUID();
		require(!field.containerAccessOpensLocks, "old saves must keep signed locks private by default");
		require(!field.allowsLockedChest(field.ownerId, true), "claim ownership must not bypass sign locks without opting in");
		field.containerAccessOpensLocks = true;
		ProtectionField reloaded = gson.fromJson(gson.toJson(field), ProtectionField.class);
		require(reloaded.containerAccessOpensLocks, "claim chest lock setting must survive persistence");
		require(reloaded.allowsLockedChest(field.ownerId, true), "opted-in claim owner must inherit chest access");
		require(reloaded.allowsLockedChest(visitor, false), "opted-in public containers must inherit public access");
		reloaded.enabled = false;
		require(!reloaded.allowsLockedChest(visitor, false), "disabled claims must not grant lock access");
	}

	private static void lockedChestInheritanceRequiresContainerAccess() {
		ProtectionField field = new ProtectionField();
		UUID visitor = UUID.randomUUID();
		field.containerAccessOpensLocks = true;
		field.grantAccess(visitor, "Builder", AccessLevel.BUILD);
		require(!field.allowsLockedChest(visitor, true), "build access alone must not open signed chests");
		field.grantAccess(visitor, "Builder", AccessLevel.CONTAINERS);
		require(field.allowsLockedChest(visitor, true), "container access must open opted-in signed chests");
		field.revokeAccess(visitor, AccessLevel.CONTAINERS);
		require(!field.allowsLockedChest(visitor, true), "revoking container access must immediately revoke inherited lock access");
	}

	private static ProtectionField field(final int radius, final int growth, final List<BlockPos> positions) {
		ProtectionField field = new ProtectionField();
		field.anchorX = 0;
		field.anchorY = 64;
		field.anchorZ = 0;
		field.minX = -radius;
		field.maxX = radius;
		field.minY = 57;
		field.maxY = 71;
		field.minZ = -radius;
		field.maxZ = radius;
		field.captureBaseGeometry();
		field.radiusIncreasePerAdditionalStone = growth;
		field.stones = new ArrayList<>();
		for (BlockPos pos : positions) field.stones.add(new FieldStone(pos));
		return field;
	}

	private static void require(final boolean condition, final String message) {
		if (!condition) throw new AssertionError(message);
	}
}
