package com.thenathe.vanillaplus.rulebook;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.thenathe.vanillaplus.config.ServerConfig;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponentInitializers;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WritableBookContent;
import net.minecraft.world.item.component.WrittenBookContent;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class RuleBookPagesTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(VanillaRegistries.createWorldLookup())
                .forEach(DataComponentInitializers.PendingComponents::apply);
    }

    @Test
    void signedAndUnsignedBooksWork() {
        ItemStack signed = new ItemStack(Items.WRITTEN_BOOK);
        signed.set(DataComponents.WRITTEN_BOOK_CONTENT, RuleBookDataTest.book("House rules", "Be kind."));
        assertEquals("House rules", RuleBookPages.fromItem(signed, "Admin").orElseThrow().title().raw());

        ItemStack quill = new ItemStack(Items.WRITABLE_BOOK);
        quill.set(DataComponents.WRITABLE_BOOK_CONTENT, new WritableBookContent(List.of(Filterable.passThrough("Be kind."))));
        WrittenBookContent unsigned = RuleBookPages.fromItem(quill, "Admin").orElseThrow();
        assertEquals("Admin", unsigned.author());
        assertEquals("Be kind.", unsigned.getPages(false).getFirst().getString());

        assertTrue(RuleBookPages.fromItem(new ItemStack(Items.BREAD), "Admin").isEmpty());
        assertTrue(RuleBookPages.fromItem(new ItemStack(Items.WRITABLE_BOOK), "Admin").isEmpty(), "nothing written yet");
        assertTrue(RuleBookPages.fromItem(ItemStack.EMPTY, "Admin").isEmpty());
    }

    @Test
    void theLastPageAsksWithTheConfiguredTexts() {
        ServerConfig config = ServerConfig.fromJson("{\"ruleBookAcceptLabel\": \"Yes!\", \"ruleBookDeclineLabel\": \" \"}");
        WrittenBookContent book = RuleBookDataTest.book("Rules", "One", "Two");
        assertEquals(2, content(RuleBookPages.toRead(book, false, config)).pages().size());

        List<Component> pages = content(RuleBookPages.toRead(book, true, config)).getPages(false);
        assertEquals(3, pages.size());
        String text = pages.getLast().getString();
        assertTrue(text.contains("Do you accept these rules?") && text.contains("Yes!") && text.contains("I decline"), text);
        List<String> commands = new ArrayList<>();
        for (Component part : pages.getLast().getSiblings()) {
            if (part.getStyle().getClickEvent() instanceof ClickEvent.RunCommand(String command)) {
                commands.add(part.getString() + " " + command);
            }
        }
        assertEquals(List.of("Yes! /vpf-rules accept", "I decline /vpf-rules decline"), commands);
    }

    @Test
    void copiesAreMarkedAndCannotBeCopied() {
        ItemStack copy = RuleBookPages.toKeep(RuleBookDataTest.book("Rules", "One"));
        assertTrue(RuleBookPages.isCopy(copy));
        assertEquals(2, content(copy).generation(), "crafting only copies generations 0 and 1");
        assertEquals(1, content(copy).pages().size());
        assertFalse(RuleBookPages.isCopy(new ItemStack(Items.WRITTEN_BOOK)));
    }

    @Test
    void settingsChangeByCommand() {
        ServerConfig config = new ServerConfig().validated();
        assertFalse(config.ruleBook, "the feature starts off");
        assertFalse(config.ruleBookWelcomeItems);
        assertEquals(16, RuleBookCommands.settingNames().size());
        assertTrue(RuleBookCommands.withSetting(config, "ruleBook", "true").orElseThrow().ruleBook);
        assertTrue(RuleBookCommands.withSetting(config, "ruleBook", "yes").isEmpty());
        assertTrue(RuleBookCommands.withSetting(config, "ruleBookReopenSeconds", "soon").isEmpty());
        assertEquals(ServerConfig.MAX_RULE_BOOK_REOPEN_SECONDS,
                RuleBookCommands.withSetting(config, "ruleBookReopenSeconds", "9000").orElseThrow().ruleBookReopenSeconds);
        assertEquals("Not today, \"friend\".",
                RuleBookCommands.withSetting(config, "ruleBookDeclineMessage", "Not today, \"friend\".").orElseThrow().ruleBookDeclineMessage);
        assertEquals(ServerConfig.MAX_RULE_BOOK_LABEL_LENGTH,
                RuleBookCommands.withSetting(config, "ruleBookAcceptLabel", "a".repeat(90)).orElseThrow().ruleBookAcceptLabel.length());
    }

    private static WrittenBookContent content(ItemStack stack) {
        return stack.get(DataComponents.WRITTEN_BOOK_CONTENT);
    }
}
