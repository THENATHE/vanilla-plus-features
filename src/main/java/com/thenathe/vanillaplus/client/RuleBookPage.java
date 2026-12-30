package com.thenathe.vanillaplus.client;

import com.thenathe.vanillaplus.client.settings.ActionRow;
import com.thenathe.vanillaplus.client.settings.KitSettingsScreen;
import com.thenathe.vanillaplus.client.settings.Setting;
import com.thenathe.vanillaplus.client.settings.SettingsPage;
import com.thenathe.vanillaplus.client.settings.TextSetting;
import com.thenathe.vanillaplus.config.ServerConfig;
import com.thenathe.vanillaplus.rulebook.RuleBookPayloads;
import com.thenathe.vanillaplus.rulebook.RuleBookPayloads.Button;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * The settings screen's "Rule book" page. The book and the welcome items are kept in the world, so its buttons ask the
 * server at once, while the settings around them are saved when the screen closes, as on every other page.
 */
final class RuleBookPage {
    private static Component status = Component.empty();

    private RuleBookPage() {
    }

    static void registerReceiver() {
        ClientPlayNetworking.registerGlobalReceiver(RuleBookPayloads.Status.TYPE, (payload, context) -> {
            status = payload.reply().getString().isEmpty() ? payload.book()
                    : Component.empty().append(payload.reply()).append("\n").append(payload.book());
            if (context.client().gui.screen() instanceof KitSettingsScreen screen) {
                screen.refresh();
            }
        });
    }

    static void addRows(SettingsPage page, ServerConfig server, ServerConfig defaults) {
        boolean inWorld = Minecraft.getInstance().getConnection() != null && ClientPlayNetworking.canSend(RuleBookPayloads.Press.TYPE);
        page.caption("rule_book");
        if (inWorld) {
            status = Component.empty();
            press(Button.STATUS);
            page.note(() -> status);
        } else {
            page.note("rule_book_in_world");
        }
        page.add(VanillaPlusSettings.toggle("rule_book", defaults.ruleBook, () -> server.ruleBook, value -> server.ruleBook = value));
        if (inWorld) {
            page.add(button("use_held_book", Button.USE_HELD_BOOK))
                    .add(button("preview_rule_book", Button.PREVIEW))
                    .add(button("ask_again", Button.ASK_AGAIN));
        }
        page.add(VanillaPlusSettings.toggle("rule_book_new_book_asks_again", defaults.ruleBookNewBookAsksAgain,
                        () -> server.ruleBookNewBookAsksAgain, value -> server.ruleBookNewBookAsksAgain = value))
                .add(VanillaPlusSettings.toggle("rule_book_operators_too", defaults.ruleBookOperatorsToo,
                        () -> server.ruleBookOperatorsToo, value -> server.ruleBookOperatorsToo = value))
                .add(VanillaPlusSettings.toggle("rule_book_copies", defaults.ruleBookCopies,
                        () -> server.ruleBookCopies, value -> server.ruleBookCopies = value))
                .caption("welcome_items")
                .add(VanillaPlusSettings.toggle("rule_book_welcome_items", defaults.ruleBookWelcomeItems,
                        () -> server.ruleBookWelcomeItems, value -> server.ruleBookWelcomeItems = value));
        if (inWorld) {
            page.add(button("open_welcome_items", Button.WELCOME_ITEMS));
        }
        page.caption("rule_book_waiting")
                .add(VanillaPlusSettings.toggle("rule_book_hold_still", defaults.ruleBookHoldStill,
                        () -> server.ruleBookHoldStill, value -> server.ruleBookHoldStill = value))
                .add(VanillaPlusSettings.toggle("rule_book_block_actions", defaults.ruleBookBlockActions,
                        () -> server.ruleBookBlockActions, value -> server.ruleBookBlockActions = value))
                .add(VanillaPlusSettings.toggle("rule_book_block_commands", defaults.ruleBookBlockCommands,
                        () -> server.ruleBookBlockCommands, value -> server.ruleBookBlockCommands = value))
                .add(VanillaPlusSettings.toggle("rule_book_protect", defaults.ruleBookProtect,
                        () -> server.ruleBookProtect, value -> server.ruleBookProtect = value))
                .add(Setting.slider("rule_book_reopen_seconds", defaults.ruleBookReopenSeconds, 1,
                        ServerConfig.MAX_RULE_BOOK_REOPEN_SECONDS, 1, VanillaPlusSettings::formatSeconds,
                        () -> server.ruleBookReopenSeconds, value -> server.ruleBookReopenSeconds = value))
                .add(Setting.slider("rule_book_timeout_minutes", defaults.ruleBookTimeoutMinutes, 0,
                        ServerConfig.MAX_RULE_BOOK_TIMEOUT_MINUTES, 1,
                        value -> value == 0 ? Component.translatable("vanilla_plus_features.rule_book.no_timeout")
                                : Component.translatable("vanilla_plus_features.minutes", value),
                        () -> server.ruleBookTimeoutMinutes, value -> server.ruleBookTimeoutMinutes = value))
                .caption("rule_book_texts")
                .add(text("rule_book_question", defaults.ruleBookQuestion, ServerConfig.MAX_RULE_BOOK_TEXT_LENGTH,
                        () -> server.ruleBookQuestion, value -> server.ruleBookQuestion = value))
                .add(text("rule_book_accept_label", defaults.ruleBookAcceptLabel, ServerConfig.MAX_RULE_BOOK_LABEL_LENGTH,
                        () -> server.ruleBookAcceptLabel, value -> server.ruleBookAcceptLabel = value))
                .add(text("rule_book_decline_label", defaults.ruleBookDeclineLabel, ServerConfig.MAX_RULE_BOOK_LABEL_LENGTH,
                        () -> server.ruleBookDeclineLabel, value -> server.ruleBookDeclineLabel = value))
                .add(text("rule_book_decline_message", defaults.ruleBookDeclineMessage, ServerConfig.MAX_RULE_BOOK_TEXT_LENGTH,
                        () -> server.ruleBookDeclineMessage, value -> server.ruleBookDeclineMessage = value))
                .add(text("rule_book_timeout_message", defaults.ruleBookTimeoutMessage, ServerConfig.MAX_RULE_BOOK_TEXT_LENGTH,
                        () -> server.ruleBookTimeoutMessage, value -> server.ruleBookTimeoutMessage = value));
    }

    private static ActionRow button(String key, Button button) {
        return new ActionRow(key, () -> press(button));
    }

    private static TextSetting text(String key, String defaultValue, int maxLength, Supplier<String> getter, Consumer<String> setter) {
        return new TextSetting(key, defaultValue, maxLength, getter, setter);
    }

    private static void press(Button button) {
        ClientPlayNetworking.send(new RuleBookPayloads.Press(button));
    }
}
