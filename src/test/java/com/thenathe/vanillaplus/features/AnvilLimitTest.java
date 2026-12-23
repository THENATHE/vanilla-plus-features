package com.thenathe.vanillaplus.features;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.thenathe.vanillaplus.config.ServerConfig;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponentInitializers;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class AnvilLimitTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        // Items get their default data when a world's data loads; bind it from the built-in registries instead.
        BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(VanillaRegistries.createWorldLookup())
                .forEach(DataComponentInitializers.PendingComponents::apply);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 39, 40, 32_767, 32_768, 65_535, 65_536, 65_600, 1_000_000, Integer.MAX_VALUE})
    void aPriceSurvivesBeingSentAs16Bits(int price) {
        assertEquals(price, AnvilLimit.receivedPrice((short) price, price));
    }

    @Test
    void theServerIsRightWhereTheClientWorkedOutSomethingElse() {
        assertEquals(52, AnvilLimit.receivedPrice(52, 45));
        assertEquals(0, AnvilLimit.receivedPrice(0, 40_000));
    }

    @Test
    void theClientOnlyExpectsAResultFromAServerThatLiftsTheLimit() {
        ServerConfig on = new ServerConfig().validated();
        assertTrue(AnvilLimit.isLiftedBy(on, on.toJson(), Set.of()));
        assertFalse(AnvilLimit.isLiftedBy(on, on.toJson(), EnumSet.of(TemperTakeover.Feature.NO_ANVIL_LIMIT)));
        assertFalse(AnvilLimit.isLiftedBy(on, "{\"version\": 1}", Set.of()), "a server from before the setting");

        ServerConfig off = new ServerConfig().validated();
        off.noAnvilLimit = false;
        assertFalse(AnvilLimit.isLiftedBy(off, off.toJson(), Set.of()));
    }

    @Test
    void thePriceIsAddedToACopyBelowTheItemsOwnLines() {
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        sword.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("Found in a cave"))));
        ItemStack before = sword.copy();

        ItemStack shown = AnvilLimit.withPrice(sword, 40_123);
        assertTrue(ItemStack.matches(before, sword), "the item itself stays as it is");
        List<Component> lines = shown.get(DataComponents.LORE).lines();
        assertEquals("Found in a cave", lines.getFirst().getString());
        TranslatableContents price = (TranslatableContents) lines.getLast().getContents();
        assertEquals("container.repair.cost", price.getKey());
        assertEquals(40_123, price.getArgs()[0]);
    }

    @Test
    void aFullDescriptionStillShowsThePrice() {
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        sword.set(DataComponents.LORE, new ItemLore(Collections.nCopies(ItemLore.MAX_LINES, Component.literal("Chapter"))));

        List<Component> lines = AnvilLimit.withPrice(sword, 101).get(DataComponents.LORE).lines();
        assertEquals(ItemLore.MAX_LINES, lines.size());
        assertEquals("container.repair.cost", ((TranslatableContents) lines.getLast().getContents()).getKey());
    }
}
