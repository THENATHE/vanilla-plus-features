package com.thenathe.vanillaplus.protection.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.thenathe.vanillaplus.config.ServerConfig;
import com.thenathe.vanillaplus.network.ServerNetworking;
import com.thenathe.vanillaplus.protection.ProtectionAndShops;
import com.thenathe.vanillaplus.protection.config.FieldDefinition;
import com.thenathe.vanillaplus.protection.config.DebugSettings;
import com.thenathe.vanillaplus.protection.field.AccessLevel;
import com.thenathe.vanillaplus.protection.field.ProtectionField;
import com.thenathe.vanillaplus.protection.field.SnitchEntry;
import com.thenathe.vanillaplus.protection.field.StoneItems;
import com.thenathe.vanillaplus.protection.claim.FieldFlag;
import com.thenathe.vanillaplus.protection.claim.FieldService;
import com.thenathe.vanillaplus.protection.claim.Permissions;
import com.thenathe.vanillaplus.protection.claim.ProtectionHandler;
import com.thenathe.vanillaplus.protection.claim.VisualizationManager;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import net.minecraft.network.chat.Component;
import com.thenathe.vanillaplus.shop.ShopMessages;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class PreciousStonesCommands {
	private static final DateTimeFormatter LOG_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
		.withZone(ZoneId.systemDefault());

	private PreciousStonesCommands() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> register(dispatcher));
	}

	private static void register(final CommandDispatcher<CommandSourceStack> dispatcher) {
		LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("protect")
			.requires(Permissions.commandRequirement(ProtectionAndShops::protectionEnabled, Permissions::useCommands, true))
			.executes(PreciousStonesCommands::summary)
			.then(Commands.literal("help").executes(PreciousStonesCommands::summary))
			.then(Commands.literal("helptext").executes(context -> helpText(context.getSource())))
			.then(Commands.literal("info")
				.executes(context -> withTarget(context, ProtectionHandler::showFieldInfo))
				.then(Commands.literal("field")
					.executes(context -> infoForPlayer(context, "field"))
					.then(Commands.argument("id", StringArgument.word())
						.executes(context -> infoById(context, StringArgument.getString(context, "id")))))
				.then(Commands.argument("player", StringArgument.word())
					.suggests(SuggestionProviders.serverOnly((server, context, builder) -> SuggestionContext.suggest(infoPlayerNames(server, context.getSource().entity()), builder)))
					.executes(PreciousStonesCommands::infoForPlayer)))
			.then(Commands.literal("fields")
				.executes(context -> listOwned(context, 1))
				.then(Commands.argument("page", IntegerArgument.integer(1))
					.executes(context -> listOwned(context, IntegerArgument.getInteger(context, "page")))))
			.then(Commands.literal("locations").executes(context -> listOwned(context, 1)))
			.then(Commands.literal("on").executes(context -> placementMode(context, true)))
			.then(Commands.literal("off").executes(context -> placementMode(context, false)))
			.then(Commands.literal("allow")
				.then(Commands.argument("player", EntityArgument.player())
					.executes(context -> trust(context, EntityArgument.getPlayer(context, "player"), AccessLevel.ALL, true, false))
					.then(Commands.argument("level", StringArgument.word())
						.suggests(SuggestionProviders.serverOnly((server, context, builder) -> SuggestionContext.suggest(AccessLevel.commandNames(), builder)))
						.executes(context -> trust(context, EntityArgument.getPlayer(context, "player"),
							accessLevel(context), true, false)))))
			.then(Commands.literal("remove")
				.then(Commands.argument("player", EntityArgument.player())
					.executes(context -> trust(context, EntityArgument.getPlayer(context, "player"), AccessLevel.ALL, false, false))
					.then(Commands.argument("level", StringArgument.word())
						.suggests(SuggestionProviders.serverOnly((server, context, builder) -> SuggestionContext.suggest(AccessLevel.commandNames(), builder)))
						.executes(context -> trust(context, EntityArgument.getPlayer(context, "player"),
							accessLevel(context), false, false)))))
			.then(Commands.literal("allowall")
				.then(Commands.argument("player", EntityArgument.player())
					.executes(context -> trust(context, EntityArgument.getPlayer(context, "player"), AccessLevel.ALL, true, true))
					.then(Commands.argument("level", StringArgument.word())
						.suggests(SuggestionProviders.serverOnly((server, context, builder) -> SuggestionContext.suggest(AccessLevel.commandNames(), builder)))
						.executes(context -> trust(context, EntityArgument.getPlayer(context, "player"),
							accessLevel(context), true, true)))))
			.then(Commands.literal("removeall")
				.then(Commands.argument("player", EntityArgument.player())
					.executes(context -> trust(context, EntityArgument.getPlayer(context, "player"), AccessLevel.ALL, false, true))
					.then(Commands.argument("level", StringArgument.word())
						.suggests(SuggestionProviders.serverOnly((server, context, builder) -> SuggestionContext.suggest(AccessLevel.commandNames(), builder)))
						.executes(context -> trust(context, EntityArgument.getPlayer(context, "player"),
							accessLevel(context), false, true)))))
			.then(Commands.literal("allowed").executes(PreciousStonesCommands::allowed))
			.then(Commands.literal("who").executes(PreciousStonesCommands::allowed))
			.then(Commands.literal("visualize")
				.executes(context -> visualize(context, null))
				.then(Commands.argument("field", StringArgument.word())
					.executes(context -> visualize(context, StringArgument.getString(context, "field")))))
			.then(Commands.literal("enable").executes(context -> enable(context, true)))
			.then(Commands.literal("disable").executes(context -> enable(context, false)))
			.then(Commands.literal("toggle")
				.then(announceCommand())
				.then(Commands.argument("flag", StringArgument.word())
					.suggests(SuggestionProviders.serverOnly((server, context, builder) -> SuggestionContext.suggest(
						java.util.stream.Stream.concat(
							java.util.stream.Stream.of("use", "doors", "gates", "containers", "chestlocks", "snitch"),
							java.util.Arrays.stream(FieldFlag.values()).map(FieldFlag::configName)
						).distinct(), builder)))
					.executes(PreciousStonesCommands::toggle)))
			.then(Commands.literal("setname")
				.then(Commands.argument("name", StringArgument.greedyString()).executes(PreciousStonesCommands::rename)))
			.then(Commands.literal("changeowner")
				.then(Commands.argument("player", EntityArgument.player()).executes(PreciousStonesCommands::changeOwner)))
			.then(Commands.literal("snitch")
				.executes(context -> snitch(context, false))
				.then(Commands.literal("clear").executes(context -> snitch(context, true))))
			.then(Commands.literal("delete")
				.executes(context -> delete(context, null))
				.then(Commands.argument("field", StringArgument.word())
					.executes(context -> delete(context, StringArgument.getString(context, "field")))))
			.then(Commands.literal("give")
				.requires(Permissions.commandRequirement(Permissions::admin, true))
				.then(Commands.argument("type", StringArgument.word())
					.suggests(SuggestionProviders.serverOnly((server, context, builder) -> SuggestionContext.suggest(ProtectionAndShops.CONFIG.definitions().keySet(), builder)))
					.executes(context -> give(context, null, 1))
					.then(Commands.argument("count", IntegerArgument.integer(1, 64))
						.executes(context -> give(context, null, IntegerArgument.getInteger(context, "count")))
						.then(Commands.argument("player", EntityArgument.player())
							.executes(context -> give(context, EntityArgument.getPlayer(context, "player"), IntegerArgument.getInteger(context, "count")))))))
			.then(Commands.literal("list")
				.requires(Permissions.commandRequirement(Permissions::admin, true))
				.executes(context -> listAll(context, 1))
				.then(Commands.argument("page", IntegerArgument.integer(1))
					.executes(context -> listAll(context, IntegerArgument.getInteger(context, "page")))))
			.then(debugCommand())
			.then(Commands.literal("reload")
				.requires(Permissions.commandRequirement(Permissions::admin, true))
				.executes(PreciousStonesCommands::reload));

		LiteralCommandNode<CommandSourceStack> node = dispatcher.register(root);
		dispatcher.register(Commands.literal("protection").requires(node.getRequirement()).executes(node.getCommand()).redirect(node));
	}

	private static LiteralArgumentBuilder<CommandSourceStack> debugCommand() {
		LiteralArgumentBuilder<CommandSourceStack> command = debugModes(Commands.literal("debug")
			.requires(Permissions.commandRequirement(Permissions::admin, true)), null);
		command.then(debugModes(Commands.literal("console"), DebugSettings.Scope.CONSOLE));
		command.then(debugModes(Commands.literal("ops"), DebugSettings.Scope.OPS));
		return command;
	}

	private static LiteralArgumentBuilder<CommandSourceStack> debugModes(
			final LiteralArgumentBuilder<CommandSourceStack> command, final DebugSettings.Scope scope) {
		return command.executes(PreciousStonesCommands::debugStatus)
			.then(Commands.literal("on").executes(context -> debug(context, scope, DebugSettings.Mode.ON)))
			.then(Commands.literal("off").executes(context -> debug(context, scope, DebugSettings.Mode.OFF)))
			.then(Commands.literal("reset").executes(context -> debug(context, scope, DebugSettings.Mode.CONFIG)));
	}

	private static int debug(final CommandContext<CommandSourceStack> context,
			final DebugSettings.Scope scope, final DebugSettings.Mode mode) {
		if (scope == null) ProtectionAndShops.DEBUG.setAll(mode);
		else ProtectionAndShops.DEBUG.set(scope, mode);
		return debugStatus(context);
	}

	private static int debugStatus(final CommandContext<CommandSourceStack> context) {
		DebugSettings debug = ProtectionAndShops.DEBUG;
		context.getSource().sendSuccess(() -> FieldService.prefixed("Console debug: "
			+ debugDescription(debug.consoleEnabled(), debug.mode(DebugSettings.Scope.CONSOLE))
			+ "; operator chat debug: " + debugDescription(debug.opsEnabled(), debug.mode(DebugSettings.Scope.OPS)) + "."), false);
		context.getSource().sendSuccess(() -> FieldService.prefixed(
			"Use /protect debug on|off|reset for both, or /protect debug console|ops on|off|reset. "
			+ "Temporary settings survive /protect reload and clear on restart; reset uses the config."), false);
		return 1;
	}

	private static String debugDescription(final boolean enabled, final DebugSettings.Mode mode) {
		return (enabled ? "ON" : "OFF") + (mode == DebugSettings.Mode.CONFIG ? " (config)" : " (temporary)");
	}

	private static int summary(final CommandContext<CommandSourceStack> context) {
        return help(context.getSource());
    }
    public static int help(CommandSourceStack source) {
        if (source.getPlayer() == null) return helpText(source);
        HelpDialogs.protection(source.getPlayer());
        return 1;
    }
    public static List<Component> content(CommandSourceStack source) {
        List<Component> lines = new ArrayList<>();
        ServerPlayer player = source.getPlayer();
        lines.add(FieldService.prefixed("Protection help - /protect or /protection (both accept the same commands)."));
        if (player != null) lines.add(ShopMessages.helpLine("You own " + ProtectionAndShops.FIELDS.ownedBy(player.getUUID()).size()
            + " field(s). Placement mode is " + (ProtectionAndShops.FIELDS.placementEnabled(player.getUUID()) ? "ON" : "OFF") + ".", false));
        helpSection(lines, "Creating and expanding claims");
        for (String line : List.of(
            "Place a configured protection stone to start a claim. Some types require sneaking or a stone issued with /protect give; see the current stones below.",
            "Add stones touching any face of the claim's stones. Horizontal additions increase horizontal radius; stacking above or below adds that stone's radius to BOTH the top and bottom, without widening the claim.",
            "Different configured stone variants can share one claim. The original stone keeps its protection rules; each added variant supplies its own expansion amount. Diagonal contact alone does not connect stones.",
            "If an addition touches stones both vertically and horizontally, it counts as vertical. Full-height claims already reach the world's top and bottom.",
            "/protect on|off - enable or disable your field-creation mode. Existing fields remain saved."
        )) lines.add(ShopMessages.helpLine(line, false));
        helpSection(lines, "Current protection stones");
        var definitions = ProtectionAndShops.CONFIG.definitions().values().stream()
            .sorted(Comparator.comparing((FieldDefinition definition) -> definition.title, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(FieldDefinition::normalizedId)).toList();
        if (definitions.isEmpty()) lines.add(ShopMessages.helpLine("No protection stones are currently configured.", false));
        boolean firstDefinition = true;
        for (FieldDefinition definition : definitions) {
            if (!firstDefinition) lines.add(Component.literal(" "));
            firstDefinition = false;
            var block = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.parse(definition.block));
            lines.add(Component.literal(definition.title + " — ").withStyle(net.minecraft.ChatFormatting.YELLOW)
                .append(Component.translatable(block.getDescriptionId()).withStyle(net.minecraft.ChatFormatting.AQUA)));
            lines.add(ShopMessages.helpLine("Starting horizontal radius: " + definition.radius + " blocks; height: "
                + (definition.fullHeight ? "full world height" : definition.effectiveHeight() + " blocks") + ".", false));
            lines.add(ShopMessages.helpLine("When added: horizontal radius +" + definition.radiusIncreasePerAdditionalStone
                + ", OR vertical range +" + definition.radius + " at both top and bottom.", false));
            lines.add(ShopMessages.helpLine("Activation: "
                + (definition.requireSneaking ? "Sneak to place." : "No sneaking required.")
                + (definition.requireIssuedStone ? " Requires an issued stone." : " Ordinary blocks work."), false));
            if (isAdmin(source)) lines.add(ShopMessages.helpLine("Issue this stone: /protect give " + definition.normalizedId() + " [count] [player].", false));
        }
        helpSection(lines, "Inspecting claims and permissions");
        for (String line : List.of(
            "/protect info - show your targeted field's current flags and statuses. /protect info <player> also shows that player's permissions in the field.",
            "Use a full player name, for example /protect info thenathe. Offline players show saved claim access; live permission overrides require them to be online.",
            "/protect fields [page] - list your fields with their owners and locations. Field IDs are shown only during debug; /protect info field <id> inspects a specific field.",
            "/protect visualize [field-id] - temporarily outline the claim boundary. Target a field stone or stand inside the field."
        )) lines.add(ShopMessages.helpLine(line, false));
        helpSection(lines, "Player access and chest locks");
        for (String line : List.of(
            "/protect allow <player> [level] | remove <player> [level] - grant/revoke access; allowall/removeall apply to every field you own.",
            "Levels: all, build, use, doors, gates, containers, entities, pvp. /protect allowed lists permissions.",
            "/protect toggle chestlocks - let claim container access open locked/shop chests; never grants destruction or sign editing."
        )) lines.add(ShopMessages.helpLine(line, false));
        helpSection(lines, "Claim settings and entry announcements");
        for (String line : List.of(
            "/protect enable|disable | toggle <flag> - change a field. Toggle aliases include use, doors, gates, containers and snitch.",
            "/protect setname <name> | changeowner <player> | delete - manage your targeted claim. /protect snitch [clear] manages its activity log.",
            "/protect toggle announce [on|off] [prefix] - show the field name to each player when they enter. Omit on/off to swap the setting; omitting the prefix keeps the saved prefix.",
            "Example: /protect setname Oakvale, then /protect toggle announce on Welcome to. Entering displays: Welcome to Oakvale.",
            "With no saved prefix, the announcement is just the field name. Announcements are private to the entrant, include the owner, and do not repeat while standing inside.",
            "For shops, sign variations, donations and locks: /shop help."
        )) lines.add(ShopMessages.helpLine(line, false));
        if (isAdmin(source)) {
            helpSection(lines, "Administration and diagnostics");
            lines.add(ShopMessages.helpLine("Admin: /protect reload | list | give <type> [count] [player]. Temporary debug: /protect debug [console|ops] on|off|reset; bare debug shows status.", false));
            lines.add(ShopMessages.helpLine("Config: visualizationLongDistance defaults to true (512-block particle sending range). Set false for 32 blocks in the settings screen, or in config/vanilla_plus_features-server.json and then /protect reload. Particle visibility also depends on the client.", false));
        }
        return List.copyOf(lines);
    }
    private static void helpSection(List<Component> lines, String title) {
        lines.add(Component.literal(" "));
        lines.add(ShopMessages.helpLine(title, true));
    }
    public static int helpText(CommandSourceStack source) {
        for (Component line : content(source)) source.sendSuccess(() -> line, false);
        source.sendSuccess(() -> ShopMessages.helpLine("--------------------------------", false), false);
        source.sendSuccess(() -> ShopMessages.helpLine("Help options: /protect help (dialog), /protect helptext (chat), /shop helptext (shop topics). /protection accepts the same commands.", false), false);
        return 1;
    }

	private static int placementMode(final CommandContext<CommandSourceStack> context, final boolean enabled) {
		ServerPlayer player = player(context);
		if (player == null) return 0;
		ProtectionAndShops.FIELDS.setPlacementEnabled(player.getUUID(), enabled);
		context.getSource().sendSuccess(() -> FieldService.prefixed("Field creation is now " + (enabled ? "ON" : "OFF") + "."), false);
		return 1;
	}

	private static int listOwned(final CommandContext<CommandSourceStack> context, final int page) {
		ServerPlayer player = player(context);
		if (player == null) return 0;
		List<ProtectionField> fields = ProtectionAndShops.FIELDS.ownedBy(player.getUUID());
		return listFields(context.getSource(), fields, page, "Your fields");
	}

	private static int listAll(final CommandContext<CommandSourceStack> context, final int page) {
		List<ProtectionField> fields = new ArrayList<>(ProtectionAndShops.FIELDS.all());
		fields.sort(Comparator.comparing(field -> field.ownerName == null ? "" : field.ownerName));
		return listFields(context.getSource(), fields, page, "All fields");
	}

	private static int listFields(final CommandSourceStack source, final List<ProtectionField> fields, final int page, final String title) {
		int perPage = 8;
		int pages = Math.max(1, (fields.size() + perPage - 1) / perPage);
		int actual = Math.min(page, pages);
		source.sendSuccess(() -> FieldService.prefixed(title + " — page " + actual + "/" + pages), false);
		boolean debug = source.getPlayer() == null ? ProtectionAndShops.DEBUG.consoleEnabled() : FieldService.debugFor(source.getPlayer());
		for (int i = (actual - 1) * perPage; i < Math.min(fields.size(), actual * perPage); i++) {
			ProtectionField field = fields.get(i);
			source.sendSuccess(() -> FieldService.prefixed(field.displayName(ProtectionAndShops.CONFIG.byId(field.typeId))
				+ " — owner: " + field.ownerName + " @ " + field.anchorX + ", " + field.anchorY + ", " + field.anchorZ
				+ " in " + dimensionName(field.dimension)
				+ (debug ? " [ID: " + FieldService.shortId(field.id) + "; dimension: " + field.dimension + "]" : "")), false);
		}
		return fields.size();
	}

	private static String dimensionName(final String dimension) {
		return switch (dimension) {
			case "minecraft:overworld" -> "Overworld";
			case "minecraft:the_nether" -> "Nether";
			case "minecraft:the_end" -> "The End";
			default -> {
				String path = dimension.substring(dimension.indexOf(':') + 1).replace('_', ' ').replace('/', ' ');
				yield path.isEmpty() ? "Custom world" : Character.toUpperCase(path.charAt(0)) + path.substring(1);
			}
		};
	}

	private static List<String> infoPlayerNames(final MinecraftServer server, final net.minecraft.world.entity.Entity source) {
		java.util.Set<String> names = new java.util.TreeSet<>();
		for (ServerPlayer player : server.getPlayerList().getPlayers()) names.add(player.getGameProfile().name());
		ServerPlayer viewer = source instanceof ServerPlayer player ? player : null;
		ProtectionField field = viewer == null ? null : targetField(viewer);
		if (field != null && (ProtectionAndShops.CONFIG.config().publicFieldInfo
			|| field.hasAnyAccess(viewer.getUUID()) || Permissions.bypass(viewer))) {
			if (field.ownerName != null) names.add(field.ownerName);
			for (var access : field.allowedPlayers.values()) if (access.playerName != null) names.add(access.playerName);
		}
		return List.copyOf(names);
	}

	private static int infoForPlayer(final CommandContext<CommandSourceStack> context) {
		return infoForPlayer(context, StringArgument.getString(context, "player"));
	}

	private static int infoForPlayer(final CommandContext<CommandSourceStack> context, final String name) {
		ServerPlayer viewer = player(context);
		if (viewer == null) return 0;
		ProtectionField field = targetField(viewer);
		var subject = com.thenathe.vanillaplus.shop.ShopPlayers.resolveExact(viewer, name);
		if (subject == null && field != null) {
			if (name.equalsIgnoreCase(field.ownerName)) subject = new net.minecraft.server.players.NameAndId(field.ownerId, field.ownerName);
			else for (var entry : field.allowedPlayers.entrySet()) {
				if (name.equalsIgnoreCase(entry.getValue().playerName)) {
					subject = new net.minecraft.server.players.NameAndId(entry.getKey(), entry.getValue().playerName);
					break;
				}
			}
		}
		// Preserve the previous short-ID invocation; explicit "info field <id>" avoids name collisions.
		if (subject == null && name.matches("(?i)[0-9a-f-]{8,36}") && FieldService.findByShortId(name) != null) return infoById(context, name);
		if (field == null) return fail(context.getSource(), "Look at or stand inside a field.");
		if (subject == null) return fail(context.getSource(), "Unknown player. Use their full name; they must have joined or be listed in this field.");
		ProtectionHandler.showFieldInfo(viewer, field, subject.id(), subject.name());
		return 1;
	}

	private static LiteralArgumentBuilder<CommandSourceStack> announceCommand() {
		LiteralArgumentBuilder<CommandSourceStack> command = Commands.literal("announce")
			.executes(context -> announce(context, null, null))
			.then(Commands.argument("prefix", StringArgument.greedyString())
				.executes(context -> announce(context, null, StringArgument.getString(context, "prefix"))));
		for (boolean state : new boolean[]{true, false}) {
			command.then(Commands.literal(state ? "on" : "off")
				.executes(context -> announce(context, state, null))
				.then(Commands.argument("prefix", StringArgument.greedyString())
					.executes(context -> announce(context, state, StringArgument.getString(context, "prefix")))));
		}
		return command;
	}

	private static int announce(final CommandContext<CommandSourceStack> context, final Boolean state, final String prefix) {
		String cleaned = prefix == null ? null : prefix.strip();
		if (cleaned != null && cleaned.length() > 128) return fail(context.getSource(), "Announcement prefixes must contain at most 128 characters.");
		return withOwnedTarget(context, field -> {
			field.announce = state == null ? !field.announce : state;
			if (cleaned != null) field.announcementPrefix = cleaned;
			ProtectionAndShops.FIELDS.markDirty();
			context.getSource().sendSuccess(() -> FieldService.prefixed("Entry announcements are now " + (field.announce ? "ON" : "OFF") + "."), false);
			if (field.announce) context.getSource().sendSuccess(() -> FieldService.entryAnnouncement(field), false);
		});
	}

	private static int infoById(final CommandContext<CommandSourceStack> context, final String id) {
		ServerPlayer player = player(context);
		ProtectionField field = FieldService.findByShortId(id);
		if (player == null || field == null) return fail(context.getSource(), "Field not found.");
		ProtectionHandler.showFieldInfo(player, field);
		return 1;
	}

	private static int allowed(final CommandContext<CommandSourceStack> context) {
		return withOwnedTarget(context, field -> context.getSource().sendSuccess(
			() -> FieldService.prefixed("Allowed in " + field.displayName(ProtectionAndShops.CONFIG.byId(field.typeId)) + ": "
				+ (field.accessList().isEmpty() ? "nobody" : String.join("; ", field.accessList()))), false));
	}

	private static int trust(
		final CommandContext<CommandSourceStack> context,
		final ServerPlayer target,
		final AccessLevel level,
		final boolean add,
		final boolean all
	) {
		if (level == null) return fail(context.getSource(), "Unknown allow level. Use all, build, use, doors, gates, containers, entities, or pvp.");
		ServerPlayer owner = player(context);
		if (owner == null) return 0;
		if (owner.getUUID().equals(target.getUUID())) return fail(context.getSource(), "You are already the owner.");
		List<ProtectionField> fields;
		if (all) {
			fields = ProtectionAndShops.FIELDS.ownedBy(owner.getUUID());
		} else {
			ProtectionField field = targetField(owner);
			if (field == null || (!field.isOwner(owner.getUUID()) && !Permissions.admin(owner))) {
				return fail(context.getSource(), "Look at or stand inside a field you own.");
			}
			fields = List.of(field);
		}

		int changed = 0;
		for (ProtectionField field : fields) {
			if (add) {
				if (field.grantAccess(target.getUUID(), target.getGameProfile().name(), level)) changed++;
			} else if (field.revokeAccess(target.getUUID(), level)) {
				changed++;
			}
		}
		if (changed > 0) ProtectionAndShops.FIELDS.markDirty();
		int result = changed;
		context.getSource().sendSuccess(() -> FieldService.prefixed((add ? "Allowed " : "Removed ")
			+ target.getGameProfile().name() + " " + level.commandName() + " " + (add ? "in " : "from ") + result + " field(s)."), false);
		return changed;
	}

	private static AccessLevel accessLevel(final CommandContext<CommandSourceStack> context) {
		return AccessLevel.parse(StringArgument.getString(context, "level"));
	}

	private static int visualize(final CommandContext<CommandSourceStack> context, final String id) {
		ServerPlayer player = player(context);
		if (player == null) return 0;
		ProtectionField field = id == null ? targetField(player) : FieldService.findByShortId(id);
		if (field == null) return fail(context.getSource(), "Field not found.");
		if (!field.dimension.equals(FieldService.dimension(player.level()))) return fail(context.getSource(), "That field is in another dimension.");
		VisualizationManager.show(player, field);
		context.getSource().sendSuccess(() -> FieldService.prefixed("Visualizing " + field.displayName(ProtectionAndShops.CONFIG.byId(field.typeId)) + "."), false);
		return 1;
	}

	private static int enable(final CommandContext<CommandSourceStack> context, final boolean enabled) {
		return withOwnedTarget(context, field -> {
			field.enabled = enabled;
			ProtectionAndShops.FIELDS.markDirty();
			context.getSource().sendSuccess(() -> FieldService.prefixed("Field " + (enabled ? "enabled." : "disabled.")), false);
		});
	}

	private static int toggle(final CommandContext<CommandSourceStack> context) {
		String requested = StringArgument.getString(context, "flag");
		if ("chestlocks".equalsIgnoreCase(requested)) {
			return withOwnedTarget(context, field -> {
				field.containerAccessOpensLocks = !field.containerAccessOpensLocks;
				ProtectionAndShops.FIELDS.markDirty();
				context.getSource().sendSuccess(() -> FieldService.prefixed(field.containerAccessOpensLocks
					? "Claim container access can now open locked and shop chests in this field. If containers are public, everyone can open them. Chest destruction and sign editing remain restricted."
					: "Claim container access no longer opens locked or shop chests in this field; their sign permissions apply."), false);
			});
		}
		FieldFlag flag = FieldFlag.parse(requested);
		if (flag == null) return fail(context.getSource(), "Unknown field flag.");
		return withOwnedTarget(context, field -> {
			FieldDefinition definition = ProtectionAndShops.CONFIG.byId(field.typeId);
			if (definition == null || definition.toggleableFlags.stream().noneMatch(value -> FieldFlag.parse(value) == flag)) {
				context.getSource().sendFailure(FieldService.prefixed("That flag is not toggleable on this field type."));
				return;
			}
			boolean current = FieldService.enabled(field, definition, flag);
			field.flagOverrides.put(flag.configName(), !current);
			ProtectionAndShops.FIELDS.markDirty();
			context.getSource().sendSuccess(() -> FieldService.prefixed(flag.configName() + " is now " + (!current ? "ON" : "OFF") + "."), false);
		});
	}

	private static int rename(final CommandContext<CommandSourceStack> context) {
		String name = StringArgument.getString(context, "name").trim();
		if (name.isEmpty() || name.length() > 64) return fail(context.getSource(), "Names must contain 1–64 characters.");
		return withOwnedTarget(context, field -> {
			field.customName = name;
			ProtectionAndShops.FIELDS.markDirty();
			context.getSource().sendSuccess(() -> FieldService.prefixed("Field renamed to " + name + "."), false);
		});
	}

	private static int changeOwner(final CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
		ServerPlayer newOwner = EntityArgument.getPlayer(context, "player");
		return withOwnedTarget(context, field -> {
			field.ownerId = newOwner.getUUID();
			field.ownerName = newOwner.getGameProfile().name();
			field.revokeAllAccess(newOwner.getUUID());
			ProtectionAndShops.FIELDS.markDirty();
			context.getSource().sendSuccess(() -> FieldService.prefixed("Ownership transferred to " + newOwner.getGameProfile().name() + "."), false);
		});
	}

	private static int snitch(final CommandContext<CommandSourceStack> context, final boolean clear) {
		ServerPlayer player = player(context);
		if (player == null) return 0;
		ProtectionField field = targetField(player);
		if (field == null || (!field.isOwner(player.getUUID()) && !Permissions.admin(player))) {
			return fail(context.getSource(), "Look at or stand inside a field you own.");
		}
		FieldDefinition definition = ProtectionAndShops.CONFIG.byId(field.typeId);
		if (definition == null || !definition.snitch) return fail(context.getSource(), "This field does not keep a snitch log.");
		if (clear) {
			field.snitchEntries.clear();
			ProtectionAndShops.FIELDS.markDirty();
			context.getSource().sendSuccess(() -> FieldService.prefixed("Snitch log cleared."), false);
			return 1;
		}
		context.getSource().sendSuccess(() -> FieldService.prefixed("Latest activity for " + field.displayName(definition) + ":"), false);
		int start = Math.max(0, field.snitchEntries.size() - 10);
		for (SnitchEntry entry : field.snitchEntries.subList(start, field.snitchEntries.size())) {
			context.getSource().sendSuccess(() -> FieldService.prefixed(LOG_TIME.format(Instant.ofEpochMilli(entry.timestamp))
				+ " — " + entry.playerName + " " + entry.action + " @ " + entry.x + "," + entry.y + "," + entry.z), false);
		}
		return field.snitchEntries.size();
	}

	private static int delete(final CommandContext<CommandSourceStack> context, final String id) {
		ServerPlayer player = context.getSource().getPlayer();
		if (id == null && player == null) return fail(context.getSource(), "Specify a field id from console.");
		ProtectionField field = id == null && player != null ? targetField(player) : FieldService.findByShortId(id);
		if (field == null) return fail(context.getSource(), "Field not found.");
		if (player != null && !field.isOwner(player.getUUID()) && !Permissions.admin(player)) {
			return fail(context.getSource(), "You do not own that field.");
		}
		ServerLevel level = findLevel(context.getSource().getServer(), field.dimension);
		if (level != null) {
			for (var stone : field.stones) {
				String blockId = field.stoneBlockId(stone);
				if (blockId == null) continue;
				var expectedBlock = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(
					net.minecraft.resources.Identifier.parse(blockId));
				if (level.getBlockState(stone.pos()).is(expectedBlock)) level.removeBlock(stone.pos(), false);
			}
		}
		ProtectionAndShops.FIELDS.remove(field.id);
		context.getSource().sendSuccess(() -> FieldService.prefixed("Deleted field "
			+ field.displayName(ProtectionAndShops.CONFIG.byId(field.typeId)) + "."), true);
		return 1;
	}

	private static int give(final CommandContext<CommandSourceStack> context, ServerPlayer target, final int count) {
		String type = StringArgument.getString(context, "type");
		FieldDefinition definition = ProtectionAndShops.CONFIG.byId(type);
		if (definition == null) return fail(context.getSource(), "Unknown field type.");
		if (target == null) target = context.getSource().getPlayer();
		if (target == null) return fail(context.getSource(), "Specify a player when using this command from console.");
		target.getInventory().placeItemBackInInventory(StoneItems.create(definition, count), net.minecraft.util.Prediction.SERVER_ONLY);
		ServerPlayer recipient = target;
		context.getSource().sendSuccess(() -> FieldService.prefixed("Gave " + count + " " + definition.title + " stone(s) to "
			+ recipient.getGameProfile().name() + "."), true);
		return count;
	}

	/** Reads the Vanilla+ Features server settings file again, which holds the protection settings. */
	private static int reload(final CommandContext<CommandSourceStack> context) {
		ServerConfig read = ServerConfig.readFile();
		if (read == null) return fail(context.getSource(), "Could not read " + ServerConfig.file().getFileName() + "; nothing changed.");
		ServerNetworking.applySettings(context.getSource().getServer(), read);
		context.getSource().sendSuccess(() -> FieldService.prefixed("Reloaded " + ProtectionAndShops.CONFIG.definitions().size() + " field type(s)."), true);
		return 1;
	}

	private static int withTarget(final CommandContext<CommandSourceStack> context, final java.util.function.BiConsumer<ServerPlayer, ProtectionField> action) {
		ServerPlayer player = player(context);
		if (player == null) return 0;
		ProtectionField field = targetField(player);
		if (field == null) return fail(context.getSource(), "Look at or stand inside a field.");
		action.accept(player, field);
		return 1;
	}

	private static int withOwnedTarget(final CommandContext<CommandSourceStack> context, final java.util.function.Consumer<ProtectionField> action) {
		ServerPlayer player = player(context);
		if (player == null) return 0;
		ProtectionField field = targetField(player);
		if (field == null || (!field.isOwner(player.getUUID()) && !Permissions.admin(player))) {
			return fail(context.getSource(), "Look at or stand inside a field you own.");
		}
		action.accept(field);
		return 1;
	}

	private static ProtectionField targetField(final ServerPlayer player) {
		HitResult hit = player.pick(Math.max(1, ProtectionAndShops.CONFIG.config().commandTargetDistance), 0.0F, false);
		if (hit.getType() == HitResult.Type.BLOCK) {
			BlockPos pos = ((BlockHitResult) hit).getBlockPos();
			ProtectionField core = ProtectionAndShops.FIELDS.atStone(FieldService.dimension(player.level()), pos);
			if (core != null) return core;
		}
		List<ProtectionField> fields = FieldService.fieldsAt(player.level(), player.getX(), player.getY(), player.getZ());
		return fields.isEmpty() ? null : fields.getFirst();
	}

	private static ServerPlayer player(final CommandContext<CommandSourceStack> context) {
		ServerPlayer player = context.getSource().getPlayer();
		if (player == null) context.getSource().sendFailure(FieldService.prefixed("This command must be run by a player."));
		return player;
	}

	private static boolean isAdmin(final CommandSourceStack source) {
		return source.getPlayer() == null || Permissions.admin(source.getPlayer());
	}

	private static int fail(final CommandSourceStack source, final String message) {
		source.sendFailure(FieldService.prefixed(message));
		return 0;
	}

	private static ServerLevel findLevel(final MinecraftServer server, final String dimension) {
		for (ServerLevel level : server.getAllLevels()) {
			if (FieldService.dimension(level).equals(dimension)) return level;
		}
		return null;
	}
}
