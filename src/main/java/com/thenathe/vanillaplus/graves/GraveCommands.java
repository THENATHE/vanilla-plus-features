package com.thenathe.vanillaplus.graves;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.thenathe.vanillaplus.config.ServerConfig;
import com.thenathe.vanillaplus.network.ServerNetworking;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Function;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

/**
 * {@code /grave}. Players need no permission for {@code help}, {@code last}, {@code nearest}, {@code list},
 * {@code optout} and {@code optin}; {@code /grave admin ...} needs operator level 2.
 */
public final class GraveCommands {
    private GraveCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("grave")
                .executes(GraveCommands::help)
                .then(Commands.literal("help").executes(GraveCommands::help))
                .then(Commands.literal("last").executes(GraveCommands::last))
                .then(Commands.literal("nearest").executes(GraveCommands::nearest))
                .then(Commands.literal("list").executes(GraveCommands::list))
                .then(Commands.literal("optout").executes(context -> setOptedOut(context, true)))
                .then(Commands.literal("optin").executes(context -> setOptedOut(context, false)))
                .then(admin()));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> admin() {
        return Commands.literal("admin").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                .then(Commands.literal("list").executes(GraveCommands::adminList))
                .then(Commands.literal("loot")
                        .then(Commands.literal("nearest")
                                .executes(context -> lootNearest(context, false))
                                .then(Commands.literal("ground").executes(context -> lootNearest(context, false)))
                                .then(Commands.literal("inventory").executes(context -> lootNearest(context, true))))
                        .then(Commands.literal("all").executes(GraveCommands::lootAll)))
                .then(Commands.literal("clear")
                        .then(Commands.literal("nearest").executes(GraveCommands::clearNearest))
                        .then(Commands.literal("all").executes(GraveCommands::clearAll)))
                .then(Commands.literal("tp")
                        .then(Commands.literal("nearest").executes(GraveCommands::teleportNearest)))
                .then(Commands.literal("reset").executes(GraveCommands::resetSettings));
    }

    // ---- players --------------------------------------------------------------------------------

    private static int help(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        source.sendSuccess(() -> Graves.message("help.title", "Graves:"), false);
        line(source, "/grave last", "help.last", "where your newest grave is");
        line(source, "/grave nearest", "help.nearest", "your nearest grave in this dimension");
        line(source, "/grave list", "help.list", "all your graves");
        line(source, "/grave optout", "help.optout", "drop your items as usual when you die, with no grave");
        line(source, "/grave optin", "help.optin", "have graves again");
        if (source.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER)) {
            line(source, "/grave admin ...", "help.admin", "list, loot, clear, tp nearest and reset (operators)");
        }
        return 1;
    }

    private static void line(CommandSourceStack source, String command, String key, String fallback) {
        source.sendSuccess(() -> Component.literal("- ").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(command).withStyle(ChatFormatting.GREEN))
                .append(Component.literal(" - ").withStyle(ChatFormatting.GRAY))
                .append(Graves.message(key, fallback)), false);
    }

    private static int last(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        if (!commandsAllowed(context.getSource())) {
            return 0;
        }
        Optional<Grave> newest = Graves.data(player.level().getServer()).newestOf(player.getUUID());
        if (newest.isEmpty()) {
            return noGraves(context.getSource());
        }
        Grave grave = newest.get();
        context.getSource().sendSuccess(() -> Graves.message("last", "Your newest grave is at %s in %s.",
                Graves.coordinates(grave.pos()), Graves.dimensionName(grave.dimension())), false);
        return 1;
    }

    private static int nearest(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        if (!commandsAllowed(context.getSource())) {
            return 0;
        }
        List<Grave> owned = Graves.data(player.level().getServer()).ownedBy(player.getUUID());
        if (owned.isEmpty()) {
            return noGraves(context.getSource());
        }
        Optional<Grave> nearest = nearestIn(owned, player.level(), player.position());
        if (nearest.isEmpty()) {
            context.getSource().sendFailure(Graves.message("none_here", "You have no graves in this dimension. /grave list shows them all."));
            return 0;
        }
        Grave grave = nearest.get();
        context.getSource().sendSuccess(() -> Graves.message("nearest", "Your nearest grave is at %s in %s.",
                Graves.coordinates(grave.pos()), Graves.dimensionName(grave.dimension())), false);
        return 1;
    }

    private static int list(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        if (!commandsAllowed(context.getSource())) {
            return 0;
        }
        List<Grave> owned = Graves.data(player.level().getServer()).ownedBy(player.getUUID());
        if (owned.isEmpty()) {
            return noGraves(context.getSource());
        }
        context.getSource().sendSuccess(() -> Graves.message("list", "Your graves:"), false);
        listByDimension(context.getSource(), owned, grave -> Graves.coordinates(grave.pos()));
        return owned.size();
    }

    private static int setOptedOut(CommandContext<CommandSourceStack> context, boolean noGraves) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        Graves.data(player.level().getServer()).setOptedOut(player.getUUID(), noGraves);
        if (noGraves) {
            context.getSource().sendSuccess(() -> Graves.message("opted_out",
                    "You'll get no graves: your items drop as usual when you die. /grave optin undoes this."), false);
        } else if (player.entityTags().contains(Graves.NO_GRAVE_TAG)) {
            context.getSource().sendSuccess(() -> Graves.message("opted_in_tagged",
                    "Your choice is saved, but you still have the \"%s\" tag, so you get no graves until an operator removes it.",
                    Graves.NO_GRAVE_TAG), false);
        } else {
            context.getSource().sendSuccess(() -> Graves.message("opted_in", "You'll get a grave again when you die."), false);
        }
        return 1;
    }

    private static boolean commandsAllowed(CommandSourceStack source) {
        if (ServerConfig.get().graveCommands) {
            return true;
        }
        source.sendFailure(Graves.message("commands_off", "Grave commands are switched off on this server."));
        return false;
    }

    private static int noGraves(CommandSourceStack source) {
        source.sendFailure(Graves.message("no_graves", "You have no graves."));
        return 0;
    }

    // ---- operators ---------------------------------------------------------------------------------

    private static int adminList(CommandContext<CommandSourceStack> context) {
        List<Grave> all = List.copyOf(Graves.data(context.getSource().getServer()).all());
        if (all.isEmpty()) {
            context.getSource().sendSuccess(() -> Graves.message("admin.none", "There are no graves."), false);
            return 0;
        }
        context.getSource().sendSuccess(() -> Graves.message("admin.list", "%s graves:", all.size()), false);
        listByDimension(context.getSource(), all, grave -> Graves.coordinates(grave.pos())
                .append(Component.literal(" " + grave.ownerName() + ", " + grave.itemCount() + " stacks, "
                        + grave.experience() + " XP").withStyle(ChatFormatting.GRAY)));
        return all.size();
    }

    private static int lootNearest(CommandContext<CommandSourceStack> context, boolean intoInventory) throws CommandSyntaxException {
        Grave grave = nearestAny(context);
        if (grave == null) {
            return 0;
        }
        boolean done = intoInventory
                ? Graves.giveContentsTo(context.getSource().getPlayerOrException(), grave)
                : Graves.dropContents(context.getSource().getServer(), grave);
        return report(context, done, grave, intoInventory ? "admin.looted_inventory" : "admin.looted",
                intoInventory ? "Took %s's grave at %s into your inventory." : "Dropped the contents of %s's grave at %s.");
    }

    private static int lootAll(CommandContext<CommandSourceStack> context) {
        MinecraftServer server = context.getSource().getServer();
        int done = 0;
        for (Grave grave : Graves.data(server).all()) {
            if (Graves.dropContents(server, grave)) {
                done++;
            }
        }
        int count = done;
        context.getSource().sendSuccess(() -> Graves.message("admin.looted_all", "Dropped the contents of %s graves where they were.", count), true);
        return count;
    }

    private static int clearNearest(CommandContext<CommandSourceStack> context) {
        Grave grave = nearestAny(context);
        if (grave == null) {
            return 0;
        }
        boolean done = Graves.destroy(context.getSource().getServer(), grave);
        return report(context, done, grave, "admin.cleared", "Cleared %s's grave at %s; what it held is gone.");
    }

    private static int clearAll(CommandContext<CommandSourceStack> context) {
        MinecraftServer server = context.getSource().getServer();
        int done = 0;
        for (Grave grave : Graves.data(server).all()) {
            if (Graves.destroy(server, grave)) {
                done++;
            }
        }
        int count = done;
        context.getSource().sendSuccess(() -> Graves.message("admin.cleared_all", "Cleared %s graves; what they held is gone.", count), true);
        return count;
    }

    private static int teleportNearest(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        Grave grave = nearestAny(context);
        if (grave == null) {
            return 0;
        }
        Vec3 target = Vec3.atBottomCenterOf(grave.pos().relative(grave.facing().getOpposite()));
        player.teleport(new TeleportTransition(player.level(), target, Vec3.ZERO, player.getYRot(), player.getXRot(),
                TeleportTransition.DO_NOTHING));
        context.getSource().sendSuccess(() -> Graves.message("admin.teleported", "Teleported to %s's grave at %s.",
                Component.literal(grave.ownerName()), Graves.coordinates(grave.pos())), false);
        return 1;
    }

    private static int resetSettings(CommandContext<CommandSourceStack> context) {
        ServerConfig defaults = new ServerConfig();
        ServerConfig updated = ServerConfig.get().copy();
        updated.graves = defaults.graves;
        updated.graveDespawn = defaults.graveDespawn;
        updated.graveDespawnTicks = defaults.graveDespawnTicks;
        updated.graveOwnerOnly = defaults.graveOwnerOnly;
        updated.graveShowName = defaults.graveShowName;
        updated.graveNameFromAfar = defaults.graveNameFromAfar;
        updated.graveKeepsExperience = defaults.graveKeepsExperience;
        updated.graveDeathMessage = defaults.graveDeathMessage;
        updated.graveCommands = defaults.graveCommands;
        updated.graveEffects = defaults.graveEffects;
        updated.graveAutoEquip = defaults.graveAutoEquip;
        updated.graveGlowing = defaults.graveGlowing;
        updated.graveGlowingItems = defaults.graveGlowingItems;
        updated.graveSneakDropsAtGrave = defaults.graveSneakDropsAtGrave;
        updated.graveInsideBlocks = defaults.graveInsideBlocks;
        updated.graveLavaProtection = defaults.graveLavaProtection;
        updated.graveWaterProtection = defaults.graveWaterProtection;
        updated.graveEndProtection = defaults.graveEndProtection;
        updated.graveVoidProtection = defaults.graveVoidProtection;
        ServerNetworking.applySettings(context.getSource().getServer(), updated);
        context.getSource().sendSuccess(() -> Graves.message("admin.reset", "Every grave setting is back to its default."), true);
        return 1;
    }

    // ---- shared ---------------------------------------------------------------------------------------

    /** The nearest grave of anyone in the command's dimension, or null after saying there is none. */
    private static Grave nearestAny(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        Optional<Grave> nearest = nearestIn(List.copyOf(Graves.data(source.getServer()).all()), source.getLevel(), source.getPosition());
        if (nearest.isEmpty()) {
            source.sendFailure(Graves.message("admin.none_here", "There are no graves in this dimension."));
            return null;
        }
        return nearest.get();
    }

    private static Optional<Grave> nearestIn(List<Grave> graves, ServerLevel level, Vec3 position) {
        Identifier dimension = level.dimension().identifier();
        return graves.stream().filter(grave -> grave.dimension().equals(dimension))
                .min(Comparator.comparingDouble(grave -> Vec3.atCenterOf(grave.pos()).distanceToSqr(position)));
    }

    private static int report(CommandContext<CommandSourceStack> context, boolean done, Grave grave, String key, String fallback) {
        if (!done) {
            context.getSource().sendFailure(Graves.message("admin.failed", "That grave couldn't be opened; the server log says why."));
            return 0;
        }
        context.getSource().sendSuccess(() -> Graves.message(key, fallback, Component.literal(grave.ownerName()),
                Graves.coordinates(grave.pos())), true);
        return 1;
    }

    private static void listByDimension(CommandSourceStack source, List<Grave> graves, Function<Grave, Component> describe) {
        Map<String, List<Grave>> byDimension = new TreeMap<>();
        for (Grave grave : graves) {
            byDimension.computeIfAbsent(grave.dimension().toString(), key -> new java.util.ArrayList<>()).add(grave);
        }
        for (List<Grave> inDimension : byDimension.values()) {
            source.sendSuccess(() -> Graves.message("in_dimension", "In %s:", Graves.dimensionName(inDimension.getFirst().dimension())), false);
            for (Grave grave : inDimension) {
                source.sendSuccess(() -> Component.literal("- ").withStyle(ChatFormatting.GRAY).append(describe.apply(grave)), false);
            }
        }
    }
}
