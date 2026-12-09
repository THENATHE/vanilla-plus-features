package com.thenathe.vanillaplus.protection.claim;

import com.thenathe.vanillaplus.protection.ProtectionAndShops;
import com.thenathe.vanillaplus.shop.ShopService;
import com.thenathe.vanillaplus.protection.config.FieldDefinition;
import com.thenathe.vanillaplus.protection.field.AccessLevel;
import com.thenathe.vanillaplus.protection.field.ProtectionField;
import com.thenathe.vanillaplus.protection.field.OwnedBlock;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.BlockEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HasCustomInventoryScreen;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.entity.vehicle.boat.AbstractChestBoat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.DaylightDetectorBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.EnderChestBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.RepeaterBlock;
import net.minecraft.world.level.block.RedstoneWireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class ProtectionHandler {
	private static final Map<UUID, Long> LAST_DENIAL = new HashMap<>();

	private ProtectionHandler() {
	}

	public static void register() {
		PlayerBlockBreakEvents.BEFORE.register(ProtectionHandler::beforeBlockBreak);
		PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
			if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) return;
			if (!ProtectionAndShops.protectionEnabled()) return;
			ProtectionField core = ProtectionAndShops.FIELDS.atStone(FieldService.dimension(serverLevel), pos);
			if (core != null) FieldService.removeStone(serverPlayer, core, pos);
			ProtectionAndShops.FIELDS.removeOwnedBlock(FieldService.dimension(serverLevel), pos);
		});

		BlockEvents.USE_ITEM_ON.register((stack, state, level, pos, player, hand, hit) ->
			onUseBlock(level, pos, state, player, stack));
		BlockEvents.USE_WITHOUT_ITEM.register((state, level, pos, player, hit) ->
			onUseBlock(level, pos, state, player, ItemStack.EMPTY));

		AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) ->
			onAttackEntity(level, player, entity));
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) ->
			onUseEntity(level, player, entity));
		ServerLivingEntityEvents.ALLOW_DAMAGE.register(ProtectionHandler::allowDamage);
		ServerTickEvents.END_SERVER_TICK.register(PlayerFieldTracker::tick);
	}

	public static boolean canPlace(final ServerPlayer player, final ServerLevel level, final BlockPos pos, final boolean notify) {
		if (Permissions.bypass(player)) return true;
		ProtectionField field = unauthorizedField(level, pos, FieldFlag.PREVENT_PLACE, player, AccessLevel.BUILD);
		if (field != null) {
			if (notify) deny(player, "You cannot place blocks in " + field.displayName(ProtectionAndShops.CONFIG.byId(field.typeId)) + ".");
			logAt(level, pos, player, "attempted place");
			return false;
		}
		if (ProtectionAndShops.protectionEnabled() && ProtectionAndShops.CONFIG.config().preventPlaceEverywhere) {
			boolean inOwnField = FieldService.fieldsAt(level, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D)
				.stream().anyMatch(candidate -> FieldService.isAuthorized(player, candidate, AccessLevel.BUILD));
			if (!inOwnField) {
				if (notify) deny(player, "Block placement is only allowed inside a field you can access.");
				return false;
			}
		}
		logAt(level, pos, player, "placed block", AccessLevel.BUILD);
		return true;
	}

	public static boolean canBreak(final ServerPlayer player, final ServerLevel level, final BlockPos pos, final boolean notify) {
		if (!ShopService.canBreak(player, level, pos, notify)) return false;
		ProtectionField core = ProtectionAndShops.FIELDS.atStone(FieldService.dimension(level), pos);
		if (core != null) {
			if (!core.isOwner(player.getUUID()) && !Permissions.admin(player)) {
				if (notify) deny(player, "Only " + core.ownerName + " can modify this field stone.");
				return false;
			}
			if (!FieldService.canRemoveStone(core, pos)) {
				if (notify) deny(player, "Removing that stone would disconnect the claim or leave a stone outside its smaller boundary.");
				return false;
			}
			return true;
		}
		if (Permissions.bypass(player) || ShopService.adminAccess(player, level, pos)) return true;
		OwnedBlock ownedBlock = ProtectionAndShops.FIELDS.ownedBlockAt(FieldService.dimension(level), pos);
		if (ownedBlock != null && !ownedBlock.ownerId.equals(player.getUUID())) {
			if (notify) deny(player, "That block belongs to " + ownedBlock.ownerName + ".");
			return false;
		}
		ProtectionField field = unauthorizedField(level, pos, FieldFlag.PREVENT_BREAK, player, AccessLevel.BUILD);
		if (field != null) {
			if (notify) deny(player, "You cannot modify blocks in " + field.displayName(ProtectionAndShops.CONFIG.byId(field.typeId)) + ".");
			return false;
		}
		return true;
	}

	public static boolean canAutomatedChange(final ServerLevel level, final BlockPos pos, final FieldFlag flag) {
		return !ShopService.isProtected(level, pos)
			&& ProtectionAndShops.FIELDS.atStone(FieldService.dimension(level), pos) == null
			&& ProtectionAndShops.FIELDS.ownedBlockAt(FieldService.dimension(level), pos) == null
			&& FieldService.effectiveField(level, pos, flag) == null;
	}

	public static void clearRuntimeState() {
		LAST_DENIAL.clear();
		PlayerFieldTracker.clear();
	}

	private static boolean beforeBlockBreak(
		final net.minecraft.world.level.Level level,
		final Player player,
		final BlockPos pos,
		final BlockState state,
		final net.minecraft.world.level.block.entity.BlockEntity blockEntity
	) {
		if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) return true;
		if (!ShopService.canBreak(serverPlayer, serverLevel, pos, true)) return false;
		ProtectionField core = ProtectionAndShops.FIELDS.atStone(FieldService.dimension(serverLevel), pos);
		if (core != null) {
			if (!core.isOwner(serverPlayer.getUUID()) && !Permissions.admin(serverPlayer)) {
				deny(serverPlayer, "Only " + core.ownerName + " can remove this field stone.");
				FieldService.log(core, serverPlayer, "attempted to break field stone", pos);
				return false;
			}
			if (!FieldService.canRemoveStone(core, pos)) {
				deny(serverPlayer, "Removing that stone would disconnect the claim or leave a stone outside its smaller boundary.");
				VisualizationManager.show(serverPlayer, core);
				return false;
			}
			return true;
		}
		if (Permissions.bypass(serverPlayer) || ShopService.adminAccess(serverPlayer, serverLevel, pos)) return true;
		OwnedBlock ownedBlock = ProtectionAndShops.FIELDS.ownedBlockAt(FieldService.dimension(serverLevel), pos);
		if (ownedBlock != null && !ownedBlock.ownerId.equals(serverPlayer.getUUID())) {
			deny(serverPlayer, "That block belongs to " + ownedBlock.ownerName + ".");
			return false;
		}

		ProtectionField field = unauthorizedField(serverLevel, pos, FieldFlag.PREVENT_BREAK, serverPlayer, AccessLevel.BUILD);
		if (field != null) {
			deny(serverPlayer, "You cannot break blocks in " + field.displayName(ProtectionAndShops.CONFIG.byId(field.typeId)) + ".");
			logAt(serverLevel, pos, serverPlayer, "attempted break");
			return false;
		}
		if (ProtectionAndShops.protectionEnabled() && ProtectionAndShops.CONFIG.config().preventBreakEverywhere) {
			boolean inOwnField = FieldService.fieldsAt(serverLevel, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D)
				.stream().anyMatch(candidate -> FieldService.isAuthorized(serverPlayer, candidate, AccessLevel.BUILD));
			if (!inOwnField) {
				deny(serverPlayer, "Block breaking is only allowed inside a field you can access.");
				return false;
			}
		}
		logAt(serverLevel, pos, serverPlayer, "broke block", AccessLevel.BUILD);
		return true;
	}

	private static InteractionResult onUseBlock(
		final net.minecraft.world.level.Level level,
		final BlockPos pos,
		final BlockState state,
		final Player player,
		final ItemStack stack
	) {
		if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) {
			return null;
		}

		if (!ShopService.canAccess(serverPlayer, serverLevel, pos, true)) return InteractionResult.FAIL;
		ProtectionField core = ProtectionAndShops.FIELDS.atStone(FieldService.dimension(serverLevel), pos);
		if (core != null && isInspectionItem(stack)) {
			showFieldInfo(serverPlayer, core);
			return InteractionResult.SUCCESS_SERVER;
		}
		OwnedBlock ownedBlock = ProtectionAndShops.FIELDS.ownedBlockAt(FieldService.dimension(serverLevel), pos);
		if (ownedBlock != null && isInspectionItem(stack)) {
			serverPlayer.sendSystemMessage(FieldService.prefixed("This unbreakable block belongs to " + ownedBlock.ownerName + "."));
			return InteractionResult.SUCCESS_SERVER;
		}
		if (Permissions.bypass(serverPlayer) || ShopService.adminAccess(serverPlayer, serverLevel, pos)) return null;

		FieldFlag requested = interactionFlag(serverLevel, pos, state);
		if (requested == null) return null;
		AccessLevel accessLevel = interactionAccess(requested);
		for (ProtectionField field : interactionFields(serverLevel, pos, state, requested)) {
			if (!FieldService.isAuthorized(serverPlayer, field, accessLevel)) {
				deny(serverPlayer, "You cannot use that in " + field.displayName(ProtectionAndShops.CONFIG.byId(field.typeId)) + ".");
				FieldService.log(field, serverPlayer, "attempted use", pos);
				return InteractionResult.FAIL;
			}
		}
		logAt(serverLevel, pos, serverPlayer, "used block", accessLevel);
		return null;
	}

	private static InteractionResult onAttackEntity(final net.minecraft.world.level.Level level, final Player player, final Entity entity) {
		if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) return InteractionResult.PASS;
		if (Permissions.bypass(serverPlayer)) return InteractionResult.PASS;
		ProtectionField field = unauthorizedField(serverLevel, entity.blockPosition(), FieldFlag.PROTECT_ENTITIES,
			serverPlayer, AccessLevel.ENTITIES);
		if (field != null) {
			deny(serverPlayer, "That entity is protected by " + field.displayName(ProtectionAndShops.CONFIG.byId(field.typeId)) + ".");
			return InteractionResult.FAIL;
		}
		return InteractionResult.PASS;
	}

	private static InteractionResult onUseEntity(final net.minecraft.world.level.Level level, final Player player, final Entity entity) {
		if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) return InteractionResult.PASS;
		if (Permissions.bypass(serverPlayer)) return InteractionResult.PASS;
		boolean opensStorage = (entity instanceof ContainerEntity
			&& (!(entity instanceof AbstractChestBoat) || serverPlayer.isSecondaryUseActive()))
			|| (entity instanceof HasCustomInventoryScreen && serverPlayer.isSecondaryUseActive());
		if (opensStorage && !canOpenEntityStorage(serverPlayer, entity, true)) return InteractionResult.FAIL;
		FieldFlag requested = opensStorage
			? FieldFlag.PROTECT_CONTAINERS : FieldFlag.PROTECT_ENTITIES;
		AccessLevel accessLevel = requested == FieldFlag.PROTECT_CONTAINERS ? AccessLevel.CONTAINERS : AccessLevel.ENTITIES;
		ProtectionField field = opensStorage ? null
			: unauthorizedField(serverLevel, entity.blockPosition(), requested, serverPlayer, accessLevel);
		if (field != null) {
			deny(serverPlayer, "That entity is protected by " + field.displayName(ProtectionAndShops.CONFIG.byId(field.typeId)) + ".");
			return InteractionResult.FAIL;
		}
		return InteractionResult.PASS;
	}

	public static boolean canOpenEntityStorage(final ServerPlayer player, final Entity entity, final boolean notify) {
		if (Permissions.bypass(player)) return true;
		ServerLevel serverLevel = player.level();
		ProtectionField field = unauthorizedField(serverLevel, entity.blockPosition(), FieldFlag.PROTECT_CONTAINERS,
			player, AccessLevel.CONTAINERS);
		if (field == null) return true;
		if (notify) deny(player, "You cannot open that storage in "
			+ field.displayName(ProtectionAndShops.CONFIG.byId(field.typeId)) + ".");
		FieldService.log(field, player, "attempted to open entity storage", entity.blockPosition());
		return false;
	}

	private static boolean allowDamage(final LivingEntity victim, final DamageSource source, final float amount) {
		if (!(victim.level() instanceof ServerLevel level)) return true;
		BlockPos pos = victim.blockPosition();

		Entity attacker = source.getEntity();
		if (victim instanceof ServerPlayer && attacker instanceof ServerPlayer attackingPlayer) {
			ProtectionField field = unauthorizedField(level, pos, FieldFlag.PREVENT_PVP,
				attackingPlayer, AccessLevel.PVP);
			if (field != null) {
				deny(attackingPlayer, "PvP is disabled in " + field.displayName(ProtectionAndShops.CONFIG.byId(field.typeId)) + ".");
				return false;
			}
		}

		if (victim instanceof ServerPlayer && attacker instanceof Mob) {
			ProtectionField field = FieldService.effectiveField(level, pos, FieldFlag.PREVENT_MOB_DAMAGE);
			if (field != null) return false;
		}

		if (!(victim instanceof ServerPlayer) && attacker instanceof ServerPlayer attackingPlayer) {
			ProtectionField field = unauthorizedField(level, pos, FieldFlag.PROTECT_ENTITIES,
				attackingPlayer, AccessLevel.ENTITIES);
			if (field != null) return false;
		}

		if (source.is(DamageTypeTags.IS_EXPLOSION)
			&& FieldService.effectiveField(level, pos, FieldFlag.PREVENT_EXPLOSIONS) != null) {
			return false;
		}
		return true;
	}

	private static FieldFlag interactionFlag(final ServerLevel level, final BlockPos pos, final BlockState state) {
		if (state.getBlock() instanceof EnderChestBlock) return null;
		if (state.is(BlockTags.DOORS) || state.is(BlockTags.TRAPDOORS)) return FieldFlag.PREVENT_DOORS;
		if (state.is(BlockTags.FENCE_GATES)) return FieldFlag.PREVENT_FENCE_GATES;
		if (level.getBlockEntity(pos) instanceof Container) return FieldFlag.PROTECT_CONTAINERS;
		if (state.is(BlockTags.BUTTONS) || state.is(BlockTags.PRESSURE_PLATES)
			|| state.getBlock() instanceof LeverBlock
			|| state.getBlock() instanceof RepeaterBlock
			|| state.getBlock() instanceof ComparatorBlock
			|| state.getBlock() instanceof DaylightDetectorBlock
			|| state.getBlock() instanceof NoteBlock
			|| state.getBlock() instanceof RedstoneWireBlock
			|| state.getBlock() instanceof BellBlock) {
			return FieldFlag.PREVENT_USE;
		}
		return null;
	}

	private static AccessLevel interactionAccess(final FieldFlag flag) {
		return switch (flag) {
			case PREVENT_DOORS -> AccessLevel.DOORS;
			case PREVENT_FENCE_GATES -> AccessLevel.GATES;
			case PROTECT_CONTAINERS -> AccessLevel.CONTAINERS;
			default -> AccessLevel.USE;
		};
	}

	private static List<ProtectionField> interactionFields(
		final ServerLevel level,
		final BlockPos pos,
		final BlockState state,
		final FieldFlag flag
	) {
		Set<ProtectionField> result = new LinkedHashSet<>();
		addInteractionFieldsAt(result, level, pos, flag);
		if (state.getBlock() instanceof DoorBlock) {
			BlockPos otherHalf = state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER ? pos.above() : pos.below();
			addInteractionFieldsAt(result, level, otherHalf, flag);
		}
		if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
			addInteractionFieldsAt(result, level, ChestBlock.getConnectedBlockPos(pos, state), flag);
		}
		return List.copyOf(result);
	}

	private static void addInteractionFieldsAt(
		final Set<ProtectionField> result,
		final ServerLevel level,
		final BlockPos pos,
		final FieldFlag flag
	) {
		for (ProtectionField field : FieldService.fieldsAt(level, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D)) {
			FieldDefinition definition = ProtectionAndShops.CONFIG.byId(field.typeId);
			if (definition != null && FieldService.enabled(field, definition, flag)) result.add(field);
		}
	}

	public static boolean canPlayerUsePressurePlate(
		final ServerPlayer player,
		final ServerLevel level,
		final BlockPos pos,
		final boolean notify
	) {
		ProtectionField field = unauthorizedField(level, pos, FieldFlag.PREVENT_USE, player, AccessLevel.USE);
		if (field == null) return true;
		if (notify && deny(player, "You cannot use that pressure plate in "
			+ field.displayName(ProtectionAndShops.CONFIG.byId(field.typeId)) + ".")) {
			FieldService.log(field, player, "attempted use", pos);
		}
		return false;
	}

	public static <T extends Entity> int allowedPressurePlateEntityCount(
		final ServerLevel level,
		final BlockPos pos,
		final Class<T> entityClass
	) {
		List<ProtectionField> fields = FieldService.protectingFields(level, pos, FieldFlag.PREVENT_USE);
		if (fields.isEmpty()) return -1;
		AABB touchBox = new AABB(
			pos.getX() + 0.125D, pos.getY(), pos.getZ() + 0.125D,
			pos.getX() + 0.875D, pos.getY() + 0.25D, pos.getZ() + 0.875D
		);
		return level.getEntitiesOfClass(entityClass, touchBox, entity ->
			!entity.isSpectator() && !entity.isIgnoringBlockTriggers()
				&& (!(entity instanceof ServerPlayer player) || fields.stream()
					.allMatch(field -> FieldService.isAuthorized(player, field, AccessLevel.USE)))
		).size();
	}

	private static ProtectionField unauthorizedField(
		final ServerLevel level,
		final BlockPos pos,
		final FieldFlag flag,
		final ServerPlayer player,
		final AccessLevel accessLevel
	) {
		return FieldService.protectingFields(level, pos, flag).stream()
			.filter(field -> accessLevel == null
				? !FieldService.isAuthorized(player, field)
				: !FieldService.isAuthorized(player, field, accessLevel))
			.findFirst().orElse(null);
	}

	private static boolean isInspectionItem(final ItemStack stack) {
		if (stack.isEmpty()) return false;
		Identifier configured = Identifier.tryParse(ProtectionAndShops.CONFIG.config().inspectionItem);
		return configured != null && configured.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()));
	}

	public static void showFieldInfo(final ServerPlayer player, final ProtectionField field) {
		showFieldInfo(player, field, null, null);
	}

	/** Reports this field's rules; other claims and signed chest rules are separate. */
	public static void showFieldInfo(
		final ServerPlayer player, final ProtectionField field, final UUID subjectId, final String subjectName
	) {
		FieldDefinition definition = ProtectionAndShops.CONFIG.byId(field.typeId);
		boolean full = ProtectionAndShops.CONFIG.config().publicFieldInfo || field.hasAnyAccess(player.getUUID()) || Permissions.bypass(player);
		player.sendSystemMessage(FieldService.prefixed(field.displayName(definition) + " — owner: " + field.ownerName));
		if (!full) return;
		player.sendSystemMessage(FieldService.prefixed("Stones: " + field.stones.size()
			+ " | Radius: " + field.effectiveHorizontalRadius() + " | Y: " + field.minY + " to " + field.maxY
			+ " | " + (field.enabled ? "Enabled" : "Disabled")));
		infoHeading(player, "Current field flags");
		for (FieldFlag flag : FieldFlag.values()) {
			infoStatus(player, flagLabel(flag), definition != null && FieldService.enabled(field, definition, flag), "ON", "OFF", "");
		}
		infoStatus(player, "Claim access opens locked/shop chests", field.enabled && field.containerAccessOpensLocks,
			"ON", "OFF", " (/protect toggle chestlocks)");
		infoStatus(player, "Entry announcement", field.enabled && field.announce, "ON", "OFF",
			field.announcementPrefix == null || field.announcementPrefix.isBlank() ? " (field name only)" : " (prefix: " + field.announcementPrefix + ")");
		if (!field.enabled) player.sendSystemMessage(FieldService.prefixed("The field is disabled; its protection flags are inactive."));
		infoHeading(player, "Player access");
		player.sendSystemMessage(FieldService.prefixed("Allowed players: "
			+ (field.accessList().isEmpty() ? "nobody" : String.join("; ", field.accessList()))));
		if (subjectId != null) showPlayerPermissions(player, field, definition, subjectId, subjectName);
		FieldService.debug(player, "Field ID: " + field.id + " | Bounds: " + field.minX + "," + field.minY + "," + field.minZ
			+ " to " + field.maxX + "," + field.maxY + "," + field.maxZ);
	}

	private static void showPlayerPermissions(
		final ServerPlayer viewer, final ProtectionField field, final FieldDefinition definition,
		final UUID subjectId, final String subjectName
	) {
		ServerPlayer subject = viewer.level().getServer().getPlayerList().getPlayer(subjectId);
		boolean bypass = subject != null && Permissions.bypass(subject);
		boolean owner = field.isOwner(subjectId);
		infoHeading(viewer, "Permissions for " + subjectName);
		viewer.sendSystemMessage(FieldService.prefixed("For this field; other claims, owned blocks and chest signs can affect the result."));
		if (subject == null) viewer.sendSystemMessage(FieldService.prefixed("Player is offline: showing saved claim permissions; live administrator/bypass permissions are unavailable."));
		else infoStatus(viewer, "Protection bypass", bypass, "ON", "OFF", " (does not bypass chest locks)");
		infoStatus(viewer, "Manage field", owner || subject != null && Permissions.admin(subject), "ALLOWED", "DENIED",
			owner ? " (owner)" : " (owner or protection administrator only)");
		permissionStatus(viewer, field, definition, subjectId, bypass, "Place ordinary blocks", FieldFlag.PREVENT_PLACE, AccessLevel.BUILD,
			ProtectionAndShops.CONFIG.config().preventPlaceEverywhere);
		permissionStatus(viewer, field, definition, subjectId, bypass, "Break ordinary blocks", FieldFlag.PREVENT_BREAK, AccessLevel.BUILD,
			ProtectionAndShops.CONFIG.config().preventBreakEverywhere);
		permissionStatus(viewer, field, definition, subjectId, bypass, "Use controls", FieldFlag.PREVENT_USE, AccessLevel.USE, false);
		permissionStatus(viewer, field, definition, subjectId, bypass, "Open doors/trapdoors", FieldFlag.PREVENT_DOORS, AccessLevel.DOORS, false);
		permissionStatus(viewer, field, definition, subjectId, bypass, "Open fence gates", FieldFlag.PREVENT_FENCE_GATES, AccessLevel.GATES, false);
		permissionStatus(viewer, field, definition, subjectId, bypass, "Open ordinary containers", FieldFlag.PROTECT_CONTAINERS, AccessLevel.CONTAINERS, false);
		permissionStatus(viewer, field, definition, subjectId, bypass, "Interact with protected entities", FieldFlag.PROTECT_ENTITIES, AccessLevel.ENTITIES, false);
		permissionStatus(viewer, field, definition, subjectId, bypass, "Pass the PvP restriction", FieldFlag.PREVENT_PVP, AccessLevel.PVP, false);
		boolean protectedContainers = definition != null && FieldService.enabled(field, definition, FieldFlag.PROTECT_CONTAINERS);
		boolean inherited = definition != null && field.allowsLockedChest(subjectId, protectedContainers);
		infoStatus(viewer, "Locked/shop chest access from this claim", inherited, "GRANTED", "NOT GRANTED",
			" (opening only; chest members and /shop admin are separate)");
	}

	private static void permissionStatus(
		final ServerPlayer viewer, final ProtectionField field, final FieldDefinition definition,
		final UUID subjectId, final boolean bypass, final String label, final FieldFlag flag,
		final AccessLevel access, final boolean requiredEverywhere
	) {
		boolean granted = field.hasAccess(subjectId, access);
		boolean restricted = definition != null && FieldService.enabled(field, definition, flag);
		boolean allowed = bypass || granted && (!requiredEverywhere || field.enabled) || !restricted && !requiredEverywhere;
		String reason = bypass ? "protection bypass" : field.isOwner(subjectId) && allowed ? "owner"
			: granted && (!requiredEverywhere || field.enabled) ? "granted " + access.commandName() + " access"
			: restricted ? "requires " + access.commandName() + " access"
			: requiredEverywhere ? "server requires build access to a field here"
			: "public: this restriction is off";
		infoStatus(viewer, label, allowed, "ALLOWED", "DENIED", " (" + reason + ")");
	}

	private static void infoHeading(final ServerPlayer player, final String title) {
		player.sendSystemMessage(Component.literal(title).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
	}

	private static void infoStatus(
		final ServerPlayer player, final String label, final boolean value,
		final String positive, final String negative, final String suffix
	) {
		player.sendSystemMessage(Component.literal(label + ": ").withStyle(ChatFormatting.GRAY)
			.append(Component.literal(value ? positive : negative).withStyle(value ? ChatFormatting.GREEN : ChatFormatting.RED))
			.append(Component.literal(suffix).withStyle(ChatFormatting.GRAY)));
	}

	private static String flagLabel(final FieldFlag flag) {
		return switch (flag) {
			case PREVENT_BREAK -> "Block breaking protection";
			case PREVENT_PLACE -> "Block placement protection";
			case PREVENT_USE -> "Control/pressure plate protection";
			case PREVENT_DOORS -> "Door/trapdoor protection";
			case PREVENT_FENCE_GATES -> "Fence gate protection";
			case PROTECT_CONTAINERS -> "Container protection";
			case PROTECT_ENTITIES -> "Entity protection";
			case PREVENT_PVP -> "PvP prevention";
			case PREVENT_EXPLOSIONS -> "Explosion protection";
			case PREVENT_FIRE -> "Fire protection";
			case PREVENT_FLUID_FLOW -> "Fluid flow protection";
			case PREVENT_MOB_SPAWN -> "Mob spawn prevention";
			case PREVENT_MOB_DAMAGE -> "Mob damage prevention";
			case SNITCH -> "Activity logging";
		};
	}

	private static void logAt(final ServerLevel level, final BlockPos pos, final ServerPlayer player, final String action) {
		for (ProtectionField candidate : FieldService.fieldsAt(level, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D)) {
			FieldService.log(candidate, player, action, pos);
		}
	}

	private static void logAt(
		final ServerLevel level,
		final BlockPos pos,
		final ServerPlayer player,
		final String action,
		final AccessLevel accessLevel
	) {
		for (ProtectionField candidate : FieldService.fieldsAt(level, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D)) {
			FieldService.log(candidate, player, action, pos, accessLevel);
		}
	}

	public static boolean deny(final ServerPlayer player, final String message) {
		if (!ProtectionAndShops.CONFIG.config().notifyOnDeniedAction) return false;
		long now = System.currentTimeMillis();
		long previous = LAST_DENIAL.getOrDefault(player.getUUID(), 0L);
		if (now - previous < 750L) return false;
		LAST_DENIAL.put(player.getUUID(), now);
		player.sendOverlayMessage(FieldService.prefixed(message));
		return true;
	}
}
