package com.thenathe.vanillaplus.rulebook;

import com.thenathe.vanillaplus.config.ServerConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.WritableBookContent;
import net.minecraft.world.item.component.WrittenBookContent;

/** Turns a held book into the rule book, and the rule book into the ones players read and take. */
final class RuleBookPages {
    // The book's answers use this mod's own command name: another mod's /rules can't get in their way.
    static final String ACCEPT_COMMAND = RuleBookCommands.OWN_NAME + " accept";
    static final String DECLINE_COMMAND = RuleBookCommands.OWN_NAME + " decline";
    /** The mark on copies, inside the item's custom data. */
    static final String COPY_KEY = "vanilla_plus_features:rule_book_copy";
    /** Vanilla's crafting copies originals and first copies, so a "copy of a copy" can't be multiplied. */
    private static final int COPY_GENERATION = 2;
    private static final String UNSIGNED_TITLE = "Rules";

    private RuleBookPages() {
    }

    /**
     * The text of a signed book, or of a book and quill as {@code holder} would have signed it; empty for any other item and
     * for a book with nothing written in it.
     */
    static Optional<WrittenBookContent> fromItem(ItemStack stack, String holder) {
        WrittenBookContent written = stack.get(DataComponents.WRITTEN_BOOK_CONTENT);
        WritableBookContent writable = stack.get(DataComponents.WRITABLE_BOOK_CONTENT);
        if (written == null && writable != null) {
            List<Filterable<Component>> pages = writable.pages().stream()
                    .map(page -> page.<Component>map(Component::literal))
                    .toList();
            written = new WrittenBookContent(Filterable.passThrough(UNSIGNED_TITLE), holder, 0, pages, true);
        }
        if (written == null || written.getPages(false).stream().allMatch(page -> page.getString().isBlank())) {
            return Optional.empty();
        }
        return Optional.of(written);
    }

    /** The book as shown on screen, with the page that asks for an answer at the end if {@code asking}. */
    static ItemStack toRead(WrittenBookContent book, boolean asking, ServerConfig config) {
        List<Filterable<Component>> pages = new ArrayList<>(book.pages());
        if (asking) {
            pages.add(Filterable.passThrough(answerPage(config)));
        }
        ItemStack stack = new ItemStack(Items.WRITTEN_BOOK);
        stack.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(book.title(), book.author(), 0, pages, true));
        return stack;
    }

    static Component answerPage(ServerConfig config) {
        return Component.empty()
                .append(Component.literal(config.ruleBookQuestion))
                .append("\n\n\n")
                .append(answer(config.ruleBookAcceptLabel, ChatFormatting.DARK_GREEN, ACCEPT_COMMAND))
                .append("\n\n\n")
                .append(answer(config.ruleBookDeclineLabel, ChatFormatting.DARK_RED, DECLINE_COMMAND));
    }

    private static MutableComponent answer(String label, ChatFormatting colour, String command) {
        return Component.literal(label).withStyle(style -> style.withColor(colour).withBold(true).withUnderlined(true)
                .withClickEvent(new ClickEvent.RunCommand("/" + command)));
    }

    /** A copy to keep: an ordinary written book, marked, that can't be copied further. */
    static ItemStack toKeep(WrittenBookContent book) {
        ItemStack stack = new ItemStack(Items.WRITTEN_BOOK);
        stack.set(DataComponents.WRITTEN_BOOK_CONTENT,
                new WrittenBookContent(book.title(), book.author(), COPY_GENERATION, book.pages(), true));
        CompoundTag mark = new CompoundTag();
        mark.putBoolean(COPY_KEY, true);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(mark));
        return stack;
    }

    static boolean isCopy(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().contains(COPY_KEY);
    }
}
