package com.thenathe.vanillaplus.rulebook;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.CommandNode;
import com.thenathe.vanillaplus.config.FeatureSwitches;
import com.thenathe.vanillaplus.config.ServerConfig;
import com.thenathe.vanillaplus.network.ServerNetworking;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.permission.v1.PermissionPredicates;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.server.players.NameAndId;

/**
 * {@code /rules}, for every player while the feature is on: read the rules, answer them and take a copy.
 * {@code /vpf-rules} does the same under a name no other mod uses, and is what the book's answers run.
 * {@code /vpf rules ...}, for operators (level 2) at any time, so everything the settings screen does also works
 * without the mod: store the book, open the welcome items, and see and change each setting.
 */
final class RuleBookCommands {
    /** The players' command under a name that is this mod's alone. */
    static final String OWN_NAME = "vpf-rules";
    private static final String SETTING_PREFIX = "ruleBook";
    /** accept, decline and copy. */
    private static final int OWN_SUBCOMMANDS = 3;

    /** A request that answers with a {@link RuleBook.Reply}. */
    private interface Request {
        RuleBook.Reply run(CommandSourceStack source) throws CommandSyntaxException;
    }

    // Kept, so that it can be told later whether /rules still runs these or another mod's commands of the same name.
    private static final Command<CommandSourceStack> READ = context -> answer(context, source -> RuleBook.read(source.getPlayerOrException()));
    private static final Command<CommandSourceStack> ACCEPT = context -> answer(context, source -> RuleBook.accept(source.getPlayerOrException()));
    private static final Command<CommandSourceStack> DECLINE = context -> answer(context, source -> RuleBook.decline(source.getPlayerOrException()));

    private static boolean rulesWereTaken;
    private static boolean rulesAreShared;

    private RuleBookCommands() {
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        rulesWereTaken = dispatcher.getRoot().getChild("rules") != null;
        // Sent as open to everyone: for a command that seems to need permission, the client asks "are you sure?" when
        // it is clicked in the book.
        for (String name : List.of("rules", OWN_NAME)) {
            dispatcher.register(Commands.literal(name)
                    .requires(PermissionPredicates.custom(context -> ServerConfig.get().ruleBook, true))
                    .executes(READ)
                    .then(Commands.literal("accept").executes(ACCEPT))
                    .then(Commands.literal("decline").executes(DECLINE))
                    .then(request("copy", source -> RuleBook.giveCopy(source.getPlayerOrException()))));
        }

        dispatcher.register(Commands.literal("vpf").then(Commands.literal("rules")
                .requires(FeatureSwitches.commandRequirement(() -> true, PermissionLevel.GAMEMASTERS))
                .executes(RuleBookCommands::status)
                .then(Commands.literal("on").executes(context -> change(context, "ruleBook", "true")))
                .then(Commands.literal("off").executes(context -> change(context, "ruleBook", "false")))
                .then(request("set", source -> RuleBook.useHeldBook(source.getPlayerOrException())))
                .then(request("preview", source -> RuleBook.preview(source.getPlayerOrException())))
                .then(request("ask", source -> RuleBook.askEveryoneAgain(source.getServer())))
                .then(request("remove", source -> RuleBook.removeBook(source.getServer())))
                .then(Commands.literal("items")
                        .executes(RuleBookCommands::openItems)
                        .then(Commands.literal("on").executes(context -> change(context, "ruleBookWelcomeItems", "true")))
                        .then(Commands.literal("off").executes(context -> change(context, "ruleBookWelcomeItems", "false"))))
                .then(Commands.literal("reset").then(Commands.argument("player", GameProfileArgument.gameProfile())
                        .executes(RuleBookCommands::reset)))
                .then(settings())));
    }

    /** Looks once every mod's commands are there, and remembers the answer for {@link #rulesAreShared}. */
    static boolean lookForSharedRules(CommandDispatcher<CommandSourceStack> dispatcher) {
        rulesAreShared = rulesWereTaken || sharesRules(dispatcher);
        return rulesAreShared;
    }

    static boolean rulesAreShared() {
        return rulesAreShared;
    }

    /**
     * Whether another mod added a /rules of its own to these commands after this one. Commands of one name are
     * merged, so a typed /rules may then run the other mod's commands and never reach this mod. The answers on the
     * book's last page don't depend on it.
     */
    static boolean sharesRules(CommandDispatcher<CommandSourceStack> dispatcher) {
        CommandNode<CommandSourceStack> rules = dispatcher.getRoot().getChild("rules");
        if (rules == null) {
            return false;
        }
        CommandNode<CommandSourceStack> accept = rules.getChild("accept");
        CommandNode<CommandSourceStack> decline = rules.getChild("decline");
        boolean allOurs = rules.getCommand() == READ && accept != null && accept.getCommand() == ACCEPT
                && decline != null && decline.getCommand() == DECLINE;
        return !allOurs || rules.getChildren().size() > OWN_SUBCOMMANDS;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> request(String name, Request request) {
        return Commands.literal(name).executes(context -> answer(context, request));
    }

    private static int answer(CommandContext<CommandSourceStack> context, Request request) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        RuleBook.Reply reply = request.run(source);
        if (!reply.done()) {
            source.sendFailure(reply.message());
            return 0;
        }
        if (!reply.message().getString().isEmpty()) {
            source.sendSuccess(reply::message, false);
        }
        return 1;
    }

    private static int status(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        boolean on = ServerConfig.get().ruleBook;
        source.sendSuccess(() -> on ? RuleBook.message("is_on", "The rule book is on.")
                : RuleBook.message("is_off", "The rule book is off. /vpf rules on switches it on."), false);
        source.sendSuccess(() -> RuleBook.status(source.getServer()), false);
        return on ? 1 : 0;
    }

    private static int openItems(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        WelcomeItemsMenu.open(context.getSource().getPlayerOrException());
        return 1;
    }

    private static int reset(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        Collection<NameAndId> players = GameProfileArgument.getGameProfiles(context, "player");
        for (NameAndId player : players) {
            RuleBook.forget(source.getServer(), player.id());
            source.sendSuccess(() -> RuleBook.message("reset",
                    "%s is asked to accept the rules again, and can get the welcome items again.", player.name()), true);
        }
        return players.size();
    }

    // ---- settings ---------------------------------------------------------------------------------------

    private static LiteralArgumentBuilder<CommandSourceStack> settings() {
        LiteralArgumentBuilder<CommandSourceStack> settings = Commands.literal("settings").executes(RuleBookCommands::listSettings);
        for (String name : settingNames()) {
            settings.then(Commands.literal(name)
                    .executes(context -> showSetting(context, name))
                    .then(Commands.argument("value", StringArgument.greedyString())
                            .executes(context -> change(context, name, StringArgument.getString(context, "value")))));
        }
        return settings;
    }

    static List<String> settingNames() {
        return json(new ServerConfig()).keySet().stream().filter(name -> name.startsWith(SETTING_PREFIX)).toList();
    }

    private static JsonObject json(ServerConfig config) {
        return JsonParser.parseString(config.toJson()).getAsJsonObject();
    }

    private static int listSettings(CommandContext<CommandSourceStack> context) {
        List<String> names = settingNames();
        names.forEach(name -> showSetting(context, name));
        return names.size();
    }

    private static int showSetting(CommandContext<CommandSourceStack> context, String name) {
        context.getSource().sendSuccess(() -> describe(name), false);
        return 1;
    }

    private static Component describe(String name) {
        return Component.literal(name + ": " + json(ServerConfig.get()).get(name).getAsString());
    }

    private static int change(CommandContext<CommandSourceStack> context, String name, String value) {
        CommandSourceStack source = context.getSource();
        Optional<ServerConfig> changed = withSetting(ServerConfig.get(), name, value);
        if (changed.isEmpty()) {
            source.sendFailure(RuleBook.message("setting_invalid", "%s can't be set to \"%s\".", name, value));
            return 0;
        }
        ServerNetworking.applySettings(source.getServer(), changed.get());
        source.sendSuccess(() -> describe(name), true);
        return 1;
    }

    /** The settings with one of them changed, or empty if {@code value} isn't of its kind. Numbers are kept in range. */
    static Optional<ServerConfig> withSetting(ServerConfig config, String name, String value) {
        JsonPrimitive current = json(config).getAsJsonPrimitive(name);
        JsonElement parsed;
        if (current.isBoolean()) {
            if (!value.equals("true") && !value.equals("false")) {
                return Optional.empty();
            }
            parsed = new JsonPrimitive(value.equals("true"));
        } else if (current.isNumber()) {
            try {
                parsed = new JsonPrimitive(Integer.parseInt(value.trim()));
            } catch (NumberFormatException notANumber) {
                return Optional.empty();
            }
        } else {
            parsed = new JsonPrimitive(value);
        }
        JsonObject change = new JsonObject();
        change.add(name, parsed);
        return Optional.ofNullable(config.changedBy(change.toString()));
    }
}
