package com.thenathe.vanillaplus.rulebook;

import com.thenathe.vanillaplus.config.FeatureSwitches;
import com.thenathe.vanillaplus.config.ServerConfig;
import com.thenathe.vanillaplus.network.ServerNetworking;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.ResolutionContext;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Prediction;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.WrittenBookContent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Players read the server's rule book and accept it before they play. An operator writes the book in the game and
 * stores it with a button or {@code /vpf rules set}; until there is one, the feature does nothing.
 *
 * <p>Whoever hasn't accepted the current edition is "waiting": the book opens for them, comes back when they close it,
 * and the mixins in {@code mixin.rulebook} keep them in place, idle and safe until they answer. The host of a
 * singleplayer or LAN world is never asked.
 */
public final class RuleBook {
    private static final Logger LOGGER = LoggerFactory.getLogger("vanilla_plus_features");
    /** When every other mod has registered its commands. */
    private static final Identifier AFTER_OTHER_MODS = Identifier.fromNamespaceAndPath("vanilla_plus_features", "after_other_mods");
    private static final int TICKS_PER_SECOND = 20;
    private static final int TICKS_PER_MINUTE = 60 * TICKS_PER_SECOND;
    /** How often the list of waiting players is checked against permissions, settings and answers. */
    private static final int REFRESH_TICKS = TICKS_PER_SECOND;
    /** Input this soon after the book opened was still on its way when the server sent it. */
    private static final int OPENING_GRACE_TICKS = TICKS_PER_SECOND;
    /** A player who was asked in mid-air lands unhurt within this time after answering. */
    private static final int LANDING_TICKS = 30 * TICKS_PER_SECOND;
    private static final int COPY_COOLDOWN_TICKS = 30 * TICKS_PER_SECOND;
    /** What a waiting player may still type. */
    private static final Set<String> ANSWER_COMMANDS =
            Set.of("rules", "rules accept", "rules decline", RuleBookCommands.OWN_NAME, RuleBookPages.ACCEPT_COMMAND, RuleBookPages.DECLINE_COMMAND);

    /** One player who still has to answer. */
    private static final class Waiting {
        private final int air;
        private int ticks;
        private int shownAt = -1;
        private int ticksSinceClosed;

        private Waiting(int air) {
            this.air = air;
        }
    }

    /** What came of an operator's request, to tell them. */
    record Reply(boolean done, Component message) {
    }

    private static final Map<UUID, Waiting> WAITING = new HashMap<>();
    private static final Map<UUID, Integer> LANDING = new HashMap<>();
    private static final Map<UUID, Integer> COPIES_TAKEN = new HashMap<>();

    private RuleBook() {
    }

    public static void initialize() {
        RuleBookPayloads.initialize();
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> RuleBookCommands.register(dispatcher));
        CommandRegistrationCallback.EVENT.addPhaseOrdering(Event.DEFAULT_PHASE, AFTER_OTHER_MODS);
        CommandRegistrationCallback.EVENT.register(AFTER_OTHER_MODS, (dispatcher, registryAccess, environment) -> {
            if (RuleBookCommands.lookForSharedRules(dispatcher)) {
                LOGGER.warn("Another mod has a /rules command too. The rule book's own answers still work; "
                        + "players who type /rules may get the other mod's, and can use /{} for this one.", RuleBookCommands.OWN_NAME);
            }
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            if (isActive(server)) {
                update(handler.player);
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            UUID player = handler.player.getUUID();
            WAITING.remove(player);
            LANDING.remove(player);
            COPIES_TAKEN.remove(player);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            WAITING.clear();
            LANDING.clear();
            COPIES_TAKEN.clear();
        });
        ServerTickEvents.END_SERVER_TICK.register(RuleBook::tick);
        FeatureSwitches.onSettingsChanged((server, before, after) -> updateEveryone(server));
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
                !(entity instanceof ServerPlayer player) || allowsDamage(player, source));
        ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) -> changedLevel(player));
    }

    static MutableComponent message(String key, String fallback, Object... arguments) {
        return Component.translatableWithFallback("vanilla_plus_features.rule_book." + key, fallback, arguments);
    }

    // ---- who has to answer ------------------------------------------------------------------------

    private static boolean isActive(MinecraftServer server) {
        return ServerConfig.get().ruleBook && RuleBookData.get(server).book() != null;
    }

    private static boolean mustAnswer(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        if (!isActive(server) || server.isSingleplayerOwner(player.nameAndId())) {
            return false;
        }
        boolean exempt = !ServerConfig.get().ruleBookOperatorsToo && player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
        return !exempt && !RuleBookData.get(server).hasAccepted(player.getUUID());
    }

    private static void updateEveryone(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            update(player);
        }
    }

    private static void update(ServerPlayer player) {
        boolean waiting = WAITING.containsKey(player.getUUID());
        boolean mustAnswer = mustAnswer(player);
        if (mustAnswer && !waiting) {
            startWaiting(player);
        } else if (waiting && !mustAnswer) {
            stopWaiting(player);
        }
    }

    private static void startWaiting(ServerPlayer player) {
        WAITING.put(player.getUUID(), new Waiting(player.getAirSupply()));
        if (player.containerMenu != player.inventoryMenu) {
            player.closeContainer();
        }
        player.stopUsingItem();
        player.stopFallFlying();
        if (player.isSleeping()) {
            player.stopSleepInBed(true, true);
        }
    }

    private static void stopWaiting(ServerPlayer player) {
        WAITING.remove(player.getUUID());
        if (player.containerMenu instanceof RuleBookMenu) {
            player.closeContainer();
        }
        if (!player.onGround()) {
            LANDING.put(player.getUUID(), LANDING_TICKS);
        }
    }

    // ---- every tick ---------------------------------------------------------------------------------

    private static void tick(MinecraftServer server) {
        if (!LANDING.isEmpty()) {
            tickLanding(server);
        }
        if (WAITING.isEmpty() && !ServerConfig.get().ruleBook) {
            return;
        }
        if (server.getTickCount() % REFRESH_TICKS == 0) {
            updateEveryone(server);
        }
        for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
            Waiting waiting = WAITING.get(player.getUUID());
            if (waiting != null) {
                tickWaiting(player, waiting);
            }
        }
    }

    private static void tickWaiting(ServerPlayer player, Waiting waiting) {
        ServerConfig config = ServerConfig.get();
        waiting.ticks++;
        if (config.ruleBookTimeoutMinutes > 0 && waiting.ticks >= config.ruleBookTimeoutMinutes * TICKS_PER_MINUTE) {
            player.connection.disconnect(Component.literal(config.ruleBookTimeoutMessage));
            return;
        }
        if (config.ruleBookProtect) {
            player.setAirSupply(waiting.air);
        }
        if (config.ruleBookHoldStill) {
            // Vanilla disconnects players who seem to hover, which is what being held in mid-air looks like.
            player.connection.resetFlyingTicks();
        }
        if (player.containerMenu instanceof RuleBookMenu) {
            waiting.ticksSinceClosed = 0;
            return;
        }
        waiting.ticksSinceClosed++;
        boolean due = waiting.shownAt < 0 || waiting.ticksSinceClosed >= config.ruleBookReopenSeconds * TICKS_PER_SECOND;
        if (due && player.isAlive() && player.connection.hasClientLoaded()) {
            waiting.shownAt = waiting.ticks;
            open(player, true);
        }
    }

    private static void tickLanding(MinecraftServer server) {
        LANDING.replaceAll((player, ticks) -> ticks - 1);
        LANDING.entrySet().removeIf(entry -> {
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            return entry.getValue() <= 0 || player == null || player.onGround() || player.isInWater();
        });
    }

    private static void open(ServerPlayer player, boolean asking) {
        WrittenBookContent book = RuleBookData.get(player.level().getServer()).book();
        if (book != null) {
            player.openMenu(new RuleBookMenu.Provider(RuleBookPages.toRead(book, asking, ServerConfig.get()), asking));
        }
    }

    // ---- what a waiting player can't do ---------------------------------------------------------------

    public static boolean holdsStill(ServerPlayer player) {
        return !WAITING.isEmpty() && ServerConfig.get().ruleBookHoldStill && WAITING.containsKey(player.getUUID());
    }

    public static boolean blocksActions(ServerPlayer player) {
        return !WAITING.isEmpty() && ServerConfig.get().ruleBookBlockActions && WAITING.containsKey(player.getUUID());
    }

    public static boolean protects(ServerPlayer player) {
        return !WAITING.isEmpty() && ServerConfig.get().ruleBookProtect && WAITING.containsKey(player.getUUID());
    }

    /** Whether {@code player} may run this command now; says why if not. */
    public static boolean allowsCommand(ServerPlayer player, String command) {
        if (!ServerConfig.get().ruleBookBlockCommands || !WAITING.containsKey(player.getUUID()) || ANSWER_COMMANDS.contains(command.trim())) {
            return true;
        }
        player.sendSystemMessage(message("answer_first", "Please answer the rule book first: /vpf-rules opens it.").withStyle(ChatFormatting.RED));
        return false;
    }

    /**
     * Only what also gets through to a player in creative mode, /kill and the void, hurts a waiting player: with
     * "Stay in place" off they could otherwise fall below the world for ever. A fall that began while waiting
     * doesn't hurt afterwards.
     */
    static boolean allowsDamage(ServerPlayer player, DamageSource source) {
        if (protects(player)) {
            return source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
        }
        return !LANDING.containsKey(player.getUUID()) || !source.is(DamageTypeTags.IS_FALL);
    }

    /**
     * Notes input that a player can't give with the book on their screen. If the server thinks it is open, it isn't:
     * a client that was still loading can lose the screen without saying so.
     */
    public static void noticeInput(ServerPlayer player) {
        Waiting waiting = WAITING.get(player.getUUID());
        if (waiting != null && player.containerMenu instanceof RuleBookMenu && waiting.ticks - waiting.shownAt > OPENING_GRACE_TICKS) {
            player.closeContainer();
        }
    }

    /**
     * The player's game drops the book's screen when it loads another dimension, without saying so. Closing it here
     * too brings it back after the usual wait, once the new surroundings are there.
     */
    static void changedLevel(ServerPlayer player) {
        if (WAITING.containsKey(player.getUUID()) && player.containerMenu instanceof RuleBookMenu) {
            player.closeContainer();
        }
    }

    /** Puts right what the player's game already showed for an action the server refused. */
    public static void refuseAction(ServerPlayer player) {
        noticeInput(player);
        player.inventoryMenu.sendAllDataToRemote();
    }

    // ---- players' commands ------------------------------------------------------------------------------

    static Reply read(ServerPlayer player) {
        if (RuleBookData.get(player.level().getServer()).book() == null) {
            return new Reply(false, noBook());
        }
        Waiting waiting = WAITING.get(player.getUUID());
        if (waiting != null) {
            waiting.shownAt = waiting.ticks;
        }
        open(player, waiting != null);
        return new Reply(true, Component.empty());
    }

    static Reply accept(ServerPlayer player) {
        if (!WAITING.containsKey(player.getUUID())) {
            return new Reply(false, nothingToAnswer());
        }
        RuleBookData data = RuleBookData.get(player.level().getServer());
        data.accept(player.getUUID());
        stopWaiting(player);
        LOGGER.info("{} accepted the rule book", player.getPlainTextName());
        if (ServerConfig.get().ruleBookWelcomeItems) {
            for (ItemStack item : data.takeWelcomeItems(player.getUUID())) {
                player.getInventory().placeItemBackInInventory(item, Prediction.SERVER_ONLY);
            }
        }
        return new Reply(true, message("accepted", "Thank you for accepting the rules. /rules shows them again."));
    }

    static Reply decline(ServerPlayer player) {
        if (!WAITING.containsKey(player.getUUID())) {
            return new Reply(false, nothingToAnswer());
        }
        LOGGER.info("{} declined the rule book", player.getPlainTextName());
        player.connection.disconnect(Component.literal(ServerConfig.get().ruleBookDeclineMessage));
        return new Reply(true, Component.empty());
    }

    /** Gives the player a marked copy to keep, one at a time. */
    static Reply giveCopy(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        WrittenBookContent book = RuleBookData.get(server).book();
        Reply reply;
        if (book == null) {
            reply = new Reply(false, noBook());
        } else if (!ServerConfig.get().ruleBookCopies) {
            reply = new Reply(false, message("copies_off", "This server doesn't hand out copies of its rules."));
        } else if (player.getInventory().contains(RuleBookPages::isCopy)) {
            reply = new Reply(false, message("copy_carried", "You already carry a copy of the rules."));
        } else if (server.getTickCount() - COPIES_TAKEN.getOrDefault(player.getUUID(), -COPY_COOLDOWN_TICKS) < COPY_COOLDOWN_TICKS) {
            reply = new Reply(false, message("copy_cooldown", "You've just had a copy. Try again in half a minute."));
        } else {
            COPIES_TAKEN.put(player.getUUID(), server.getTickCount());
            player.getInventory().placeItemBackInInventory(RuleBookPages.toKeep(book), Prediction.SERVER_ONLY);
            reply = new Reply(true, message("copy_given", "Here's a copy of the rules."));
        }
        return reply;
    }

    private static Component noBook() {
        return message("none", "This server has no rule book.");
    }

    private static Component nothingToAnswer() {
        return message("nothing_to_answer", "There's nothing for you to accept right now. /rules shows the rules.");
    }

    // ---- operators' requests ------------------------------------------------------------------------------

    /** Makes the book in the operator's hand (either one) the rule book. The operator keeps it. */
    static Reply useHeldBook(ServerPlayer operator) {
        String author = operator.getPlainTextName();
        Optional<WrittenBookContent> held = RuleBookPages.fromItem(operator.getMainHandItem(), author)
                .or(() -> RuleBookPages.fromItem(operator.getOffhandItem(), author));
        if (held.isEmpty()) {
            return new Reply(false, message("hold_a_book", "Hold a book with something written in it, then try again."));
        }
        WrittenBookContent book = held.get();
        WrittenBookContent resolved = book.resolve(ResolutionContext.create(operator.createCommandSourceStack()), operator.registryAccess());
        MinecraftServer server = operator.level().getServer();
        boolean askAgain = ServerConfig.get().ruleBookNewBookAsksAgain;
        RuleBookData.get(server).setBook(resolved == null ? book.markResolved() : resolved, askAgain);
        LOGGER.info("{} set the rule book to \"{}\"", author, book.title().raw());
        showAfresh(server);
        return new Reply(true, message("set", "\"%s\" is now the rule book.", book.title().raw()).append(offReminder()));
    }

    static Reply removeBook(MinecraftServer server) {
        if (RuleBookData.get(server).book() == null) {
            return new Reply(false, noBook());
        }
        RuleBookData.get(server).removeBook();
        updateEveryone(server);
        return new Reply(true, message("removed", "The rule book is gone; nobody is asked anymore."));
    }

    static Reply askEveryoneAgain(MinecraftServer server) {
        if (RuleBookData.get(server).book() == null) {
            return new Reply(false, noBook());
        }
        RuleBookData.get(server).askEveryoneAgain();
        showAfresh(server);
        return new Reply(true, message("asking_again", "Everyone is asked to accept the rules again.").append(offReminder()));
    }

    /** Shows the operator what new players see. The answers on the last page do nothing for them. */
    static Reply preview(ServerPlayer operator) {
        if (RuleBookData.get(operator.level().getServer()).book() == null) {
            return new Reply(false, noBook());
        }
        open(operator, true);
        return new Reply(true, Component.empty());
    }

    static void forget(MinecraftServer server, UUID player) {
        RuleBookData.get(server).forget(player);
        updateEveryone(server);
    }

    /** Asks whoever hasn't accepted, starting over with those who have the old book open. */
    private static void showAfresh(MinecraftServer server) {
        updateEveryone(server);
        WAITING.values().forEach(waiting -> waiting.shownAt = -1);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.containerMenu instanceof RuleBookMenu && WAITING.containsKey(player.getUUID())) {
                player.closeContainer();
            }
        }
    }

    private static Component offReminder() {
        return ServerConfig.get().ruleBook ? Component.empty()
                : message("still_off", " The rule book is switched off for now, so nobody sees it yet.");
    }

    /** The stored book, who accepted it and the welcome items in a few words, for operators. */
    static Component status(MinecraftServer server) {
        RuleBookData data = RuleBookData.get(server);
        WrittenBookContent book = data.book();
        MutableComponent status = book == null
                ? message("status.none", "There's no rule book yet, so nobody is asked anything. Hold a written book and use it as the rule book.")
                : message("status", "The rule book is \"%s\" by %s. Pages: %s. Players who accepted: %s. Stacks of welcome items: %s.",
                        book.title().raw(), book.author(), book.pages().size(), data.acceptedCount(), data.welcomeItemCount());
        if (RuleBookCommands.rulesAreShared()) {
            status.append(message("shared_command", " Another mod has a /rules command too. The book's answers still work; /vpf-rules is this mod's for certain."));
        }
        return status;
    }
}
