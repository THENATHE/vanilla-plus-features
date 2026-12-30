package com.thenathe.vanillaplus.rulebook;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The rule book, who accepted it and the welcome items, in the overworld's saved data
 * ({@code data/vanilla_plus_features/rule_book.dat}). All of it stays there while the feature is switched off.
 *
 * <p>Asking everyone again raises the edition instead of clearing anything: a player has accepted when the edition
 * they last accepted is the current one.
 */
public final class RuleBookData extends SavedData {
    public static final int WELCOME_SLOTS = 27;
    private static final Logger LOGGER = LoggerFactory.getLogger("vanilla_plus_features");
    private static final int FORMAT = 1;

    private record WelcomeItem(int slot, ItemStack item) {
        static final Codec<WelcomeItem> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.intRange(0, WELCOME_SLOTS - 1).fieldOf("slot").forGetter(WelcomeItem::slot),
                ItemStack.CODEC.fieldOf("item").forGetter(WelcomeItem::item)
        ).apply(instance, WelcomeItem::new));
    }

    /** What is known about one player: the edition they last accepted (0 for none) and whether they had the items. */
    private record Reader(UUID player, int accepted, boolean hadItems) {
        static final Codec<Reader> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("player").forGetter(Reader::player),
                Codec.INT.optionalFieldOf("accepted", 0).forGetter(Reader::accepted),
                Codec.BOOL.optionalFieldOf("had_items", false).forGetter(Reader::hadItems)
        ).apply(instance, Reader::new));
    }

    /** Anything that can't be read (an item of a mod that was removed, say) is kept as it was and saved back. */
    private record Saved(int format, int edition, Optional<Either<WrittenBookContent, Dynamic<?>>> book, List<Reader> readers,
                         List<Either<WelcomeItem, Dynamic<?>>> welcomeItems) {
        static final Codec<Saved> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.optionalFieldOf("format", FORMAT).forGetter(Saved::format),
                Codec.INT.optionalFieldOf("edition", 0).forGetter(Saved::edition),
                Codec.either(WrittenBookContent.CODEC, Codec.PASSTHROUGH).optionalFieldOf("book").forGetter(Saved::book),
                Reader.CODEC.listOf().optionalFieldOf("readers", List.of()).forGetter(Saved::readers),
                Codec.either(WelcomeItem.CODEC, Codec.PASSTHROUGH).listOf().optionalFieldOf("welcome_items", List.of())
                        .forGetter(Saved::welcomeItems)
        ).apply(instance, Saved::new));
    }

    public static final Codec<RuleBookData> CODEC = Saved.CODEC.xmap(RuleBookData::new, RuleBookData::toSaved);
    public static final SavedDataType<RuleBookData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath("vanilla_plus_features", "rule_book"), RuleBookData::new, CODEC, null);

    private final Map<UUID, Reader> readers = new LinkedHashMap<>();
    /** The admin's own stacks; every viewer works on this one container, and players only ever get copies. */
    private final SimpleContainer welcomeItems = new SimpleContainer(WELCOME_SLOTS) {
        @Override
        public void setChanged() {
            super.setChanged();
            RuleBookData.this.setDirty();
        }
    };
    private final List<Dynamic<?>> unreadableItems = new ArrayList<>();
    private final List<WelcomeItem> waitingItems = new ArrayList<>();
    private @Nullable WrittenBookContent book;
    private @Nullable Dynamic<?> unreadableBook;
    private int edition;

    public RuleBookData() {
    }

    private RuleBookData(Saved saved) {
        edition = saved.edition();
        saved.book().ifPresent(either -> either.ifLeft(content -> book = content).ifRight(raw -> {
            unreadableBook = raw;
            LOGGER.error("The rule book couldn't be read, so nobody is asked to accept it; it is kept as it was: {}", raw);
        }));
        for (Reader reader : saved.readers()) {
            readers.put(reader.player(), reader);
        }
        for (Either<WelcomeItem, Dynamic<?>> entry : saved.welcomeItems()) {
            entry.ifLeft(this::putWelcomeItem).ifRight(raw -> {
                unreadableItems.add(raw);
                LOGGER.error("A welcome item couldn't be read and is kept as it was: {}", raw);
            });
        }
        setDirty(false);
    }

    /**
     * Two stacks can be saved for one slot: one that couldn't be read for a while, and one an admin has put in its
     * place since. The later one moves to a free slot, or waits in the file for one if the storage is full.
     */
    private void putWelcomeItem(WelcomeItem welcome) {
        if (welcomeItems.getItem(welcome.slot()).isEmpty()) {
            welcomeItems.setItem(welcome.slot(), welcome.item());
            return;
        }
        for (int slot = 0; slot < WELCOME_SLOTS; slot++) {
            if (welcomeItems.getItem(slot).isEmpty()) {
                welcomeItems.setItem(slot, welcome.item());
                return;
            }
        }
        waitingItems.add(welcome);
        LOGGER.warn("The welcome items are full, so this one is kept in the file until a slot is free: {}", welcome.item());
    }

    private Saved toSaved() {
        List<Either<WelcomeItem, Dynamic<?>>> items = new ArrayList<>();
        for (int slot = 0; slot < WELCOME_SLOTS; slot++) {
            ItemStack stack = welcomeItems.getItem(slot);
            if (!stack.isEmpty()) {
                items.add(Either.left(new WelcomeItem(slot, stack.copy())));
            }
        }
        waitingItems.forEach(waiting -> items.add(Either.left(waiting)));
        unreadableItems.forEach(raw -> items.add(Either.right(raw)));
        Optional<Either<WrittenBookContent, Dynamic<?>>> savedBook = Optional.empty();
        if (book != null) {
            savedBook = Optional.of(Either.left(book));
        } else if (unreadableBook != null) {
            savedBook = Optional.of(Either.right(unreadableBook));
        }
        return new Saved(FORMAT, edition, savedBook, new ArrayList<>(readers.values()), items);
    }

    public static RuleBookData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public @Nullable WrittenBookContent book() {
        return book;
    }

    /** Replaces the book. The first book is always a new edition; a later one is if {@code askAgain}. */
    public void setBook(WrittenBookContent content, boolean askAgain) {
        book = content;
        unreadableBook = null;
        if (askAgain || edition == 0) {
            edition++;
        }
        setDirty();
    }

    /** Takes the book away. Who accepted it and the welcome items stay. */
    public void removeBook() {
        book = null;
        unreadableBook = null;
        setDirty();
    }

    /** Starts a new edition of the same book, which nobody has accepted yet. */
    public void askEveryoneAgain() {
        edition++;
        setDirty();
    }

    public boolean hasAccepted(UUID player) {
        Reader reader = readers.get(player);
        return reader != null && reader.accepted() == edition && edition > 0;
    }

    public void accept(UUID player) {
        readers.put(player, new Reader(player, edition, hadWelcomeItems(player)));
        setDirty();
    }

    /** How many players have accepted the current edition. */
    public int acceptedCount() {
        return (int) readers.keySet().stream().filter(this::hasAccepted).count();
    }

    public boolean hadWelcomeItems(UUID player) {
        Reader reader = readers.get(player);
        return reader != null && reader.hadItems();
    }

    /**
     * Copies of the welcome items for a player who has never had them, and notes that they now have; an empty list
     * otherwise. An empty storage gives nothing and doesn't count as having had them.
     */
    public List<ItemStack> takeWelcomeItems(UUID player) {
        if (hadWelcomeItems(player) || welcomeItems.isEmpty()) {
            return List.of();
        }
        Reader reader = readers.get(player);
        readers.put(player, new Reader(player, reader == null ? 0 : reader.accepted(), true));
        setDirty();
        return welcomeItems.getItems().stream().filter(stack -> !stack.isEmpty()).map(ItemStack::copy).toList();
    }

    /** Forgets one player: they are asked again and can get the welcome items again. */
    public boolean forget(UUID player) {
        if (readers.remove(player) == null) {
            return false;
        }
        setDirty();
        return true;
    }

    public SimpleContainer welcomeItems() {
        return welcomeItems;
    }

    public int welcomeItemCount() {
        return (int) welcomeItems.getItems().stream().filter(stack -> !stack.isEmpty()).count();
    }
}
