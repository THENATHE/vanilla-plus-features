package com.thenathe.vanillaplus.rulebook;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.DynamicOps;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentInitializers;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Who accepted which edition, the welcome items handed out once, and all of it surviving a save. */
class RuleBookDataTest {
    private static final UUID STEVE = new UUID(1, 1);
    private static final UUID ALEX = new UUID(2, 2);
    private static DynamicOps<Tag> ops;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        HolderLookup.Provider registries = VanillaRegistries.createWorldLookup();
        BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(registries).forEach(DataComponentInitializers.PendingComponents::apply);
        ops = registries.createSerializationContext(NbtOps.INSTANCE);
    }

    static WrittenBookContent book(String title, String... pages) {
        return new WrittenBookContent(Filterable.passThrough(title), "Admin", 0,
                Arrays.stream(pages).map(page -> Filterable.<Component>passThrough(Component.literal(page))).toList(), true);
    }

    @Test
    void aNewBookAsksAgainOnlyWhenTold() {
        RuleBookData data = new RuleBookData();
        assertFalse(data.hasAccepted(STEVE), "nothing to accept yet");
        data.setBook(book("Rules", "Be kind."), false);
        assertFalse(data.hasAccepted(STEVE), "the first book is new to everyone, whatever the setting");
        data.accept(STEVE);
        assertTrue(data.hasAccepted(STEVE));
        assertFalse(data.hasAccepted(ALEX));

        data.setBook(book("Rules", "Be kind!"), false);
        assertTrue(data.hasAccepted(STEVE), "a fixed typo asks nobody");
        data.setBook(book("Rules", "Be kind, always."), true);
        assertFalse(data.hasAccepted(STEVE));
        assertEquals(0, data.acceptedCount());

        data.accept(STEVE);
        data.askEveryoneAgain();
        assertFalse(data.hasAccepted(STEVE));
    }

    @Test
    void welcomeItemsAreGivenOnceAndAsCopies() {
        RuleBookData data = new RuleBookData();
        data.setBook(book("Rules", "Be kind."), true);
        data.accept(STEVE);
        assertTrue(data.takeWelcomeItems(STEVE).isEmpty());
        assertFalse(data.hadWelcomeItems(STEVE), "an empty storage doesn't use up the one time");

        data.welcomeItems().setItem(3, new ItemStack(Items.BREAD, 8));
        data.welcomeItems().setItem(20, new ItemStack(Items.STONE_PICKAXE));
        List<ItemStack> given = data.takeWelcomeItems(STEVE);
        assertEquals(2, given.size());
        given.forEach(stack -> stack.setCount(0));
        assertEquals(8, data.welcomeItems().getItem(3).getCount(), "what players do with theirs never reaches the storage");
        assertNotSame(given.getFirst(), data.welcomeItems().getItem(3));

        assertTrue(data.takeWelcomeItems(STEVE).isEmpty());
        data.setBook(book("New rules", "Be kinder."), true);
        data.accept(STEVE);
        assertTrue(data.takeWelcomeItems(STEVE).isEmpty(), "a new book doesn't give them again");
        assertEquals(2, data.takeWelcomeItems(ALEX).size());

        assertTrue(data.forget(STEVE));
        assertFalse(data.hasAccepted(STEVE));
        assertEquals(2, data.takeWelcomeItems(STEVE).size(), "after a reset they can have them again");
    }

    @Test
    void everythingComesBackFromASave() {
        RuleBookData data = new RuleBookData();
        data.setBook(book("Server rules", "One", "Two"), true);
        data.setBook(book("Server rules", "One", "Two", "Three"), true);
        ItemStack named = new ItemStack(Items.BREAD, 5);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Welcome bread"));
        data.welcomeItems().setItem(26, named);
        data.accept(STEVE);
        data.takeWelcomeItems(STEVE);

        RuleBookData loaded = reload(save(data));
        assertEquals(data.book(), loaded.book());
        assertTrue(loaded.hasAccepted(STEVE));
        assertTrue(loaded.hadWelcomeItems(STEVE));
        assertFalse(loaded.hasAccepted(ALEX));
        assertTrue(ItemStack.matches(named, loaded.welcomeItems().getItem(26)));
        assertEquals(1, loaded.welcomeItemCount());
        assertFalse(loaded.isDirty());
        loaded.welcomeItems().setItem(0, new ItemStack(Items.APPLE));
        assertTrue(loaded.isDirty(), "changing the storage marks the data for saving");
    }

    @Test
    void whatCannotBeReadIsKept() {
        RuleBookData data = new RuleBookData();
        data.setBook(book("Rules", "One"), true);
        data.accept(STEVE);
        data.welcomeItems().setItem(0, new ItemStack(Items.APPLE));
        data.welcomeItems().setItem(1, new ItemStack(Items.BREAD));
        CompoundTag saved = save(data);
        ListTag items = saved.getListOrEmpty("welcome_items");
        items.getCompoundOrEmpty(1).getCompoundOrEmpty("item").putString("id", "removed_mod:gadget");
        saved.getCompoundOrEmpty("book").remove("author");

        RuleBookData loaded = reload(saved);
        assertNull(loaded.book(), "nobody is asked to accept a book that can't be shown");
        assertTrue(loaded.hasAccepted(STEVE));
        assertEquals(1, loaded.welcomeItemCount());

        CompoundTag again = save(loaded);
        assertEquals("Rules", again.getCompoundOrEmpty("book").getCompoundOrEmpty("title").getStringOr("raw",
                again.getCompoundOrEmpty("book").getStringOr("title", "")));
        assertTrue(again.getListOrEmpty("welcome_items").toString().contains("removed_mod:gadget"));
        assertEquals(2, again.getListOrEmpty("welcome_items").size());
    }

    /** As after a mod's item couldn't be read for a while and an admin filled its slot in the meantime. */
    @Test
    void twoStacksSavedForOneSlotAreBothKept() {
        RuleBookData data = new RuleBookData();
        data.welcomeItems().setItem(0, new ItemStack(Items.APPLE));
        data.welcomeItems().setItem(1, new ItemStack(Items.BREAD, 3));
        CompoundTag saved = save(data);
        saved.getListOrEmpty("welcome_items").getCompoundOrEmpty(1).putInt("slot", 0);

        RuleBookData loaded = reload(saved);
        assertEquals(2, loaded.welcomeItemCount());
        assertTrue(loaded.welcomeItems().getItem(0).is(Items.APPLE));
        assertEquals(3, loaded.welcomeItems().countItem(Items.BREAD));

        for (int slot = 0; slot < RuleBookData.WELCOME_SLOTS; slot++) {
            data.welcomeItems().setItem(slot, new ItemStack(Items.APPLE));
        }
        CompoundTag full = save(data);
        ListTag items = full.getListOrEmpty("welcome_items");
        CompoundTag extra = items.getCompoundOrEmpty(0).copy();
        extra.getCompoundOrEmpty("item").putString("id", "minecraft:bread");
        items.add(extra);

        CompoundTag again = save(reload(full));
        assertEquals(RuleBookData.WELCOME_SLOTS + 1, again.getListOrEmpty("welcome_items").size(), "a stack without a free slot stays in the file");
        assertTrue(again.getListOrEmpty("welcome_items").toString().contains("minecraft:bread"));
    }

    private static CompoundTag save(RuleBookData data) {
        Tag saved = RuleBookData.CODEC.encodeStart(ops, data).getOrThrow();
        assertNotNull(saved);
        return (CompoundTag) saved.copy();
    }

    private static RuleBookData reload(CompoundTag saved) {
        return RuleBookData.CODEC.parse(ops, saved).getOrThrow();
    }
}
