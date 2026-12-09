package com.thenathe.vanillaplus.hoppers;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponentInitializers;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.DyedItemColor;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class FilterMatchTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        // Items get their default data when a world's data loads; bind it from the built-in registries instead.
        BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(VanillaRegistries.createWorldLookup())
                .forEach(DataComponentInitializers.PendingComponents::apply);
    }

    @Test
    void theSameItemMatchesWhateverItsCount() {
        assertTrue(FilterMatch.matches(new ItemStack(Items.COBBLESTONE), new ItemStack(Items.COBBLESTONE, 64)));
        assertFalse(FilterMatch.matches(new ItemStack(Items.COBBLESTONE), new ItemStack(Items.DIRT)));
    }

    @Test
    void damageIsIgnored() {
        ItemStack worn = new ItemStack(Items.IRON_PICKAXE);
        worn.setDamageValue(100);
        assertTrue(FilterMatch.matches(new ItemStack(Items.IRON_PICKAXE), worn));
        assertTrue(FilterMatch.matches(worn, new ItemStack(Items.IRON_PICKAXE)));
    }

    @Test
    void aNamedFilterOnlyTakesTheSameName() {
        ItemStack filter = new ItemStack(Items.DIAMOND);
        filter.set(DataComponents.CUSTOM_NAME, Component.literal("Rent"));
        ItemStack same = new ItemStack(Items.DIAMOND);
        same.set(DataComponents.CUSTOM_NAME, Component.literal("Rent"));
        ItemStack other = new ItemStack(Items.DIAMOND);
        other.set(DataComponents.CUSTOM_NAME, Component.literal("Savings"));
        assertTrue(FilterMatch.matches(filter, same));
        assertFalse(FilterMatch.matches(filter, other));
        assertFalse(FilterMatch.matches(filter, new ItemStack(Items.DIAMOND)));
    }

    @Test
    void aPlainFilterTakesNamedItemsToo() {
        ItemStack named = new ItemStack(Items.DIAMOND);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Rent"));
        assertTrue(FilterMatch.matches(new ItemStack(Items.DIAMOND), named));
    }

    @Test
    void potionsMatchByWhatIsInThem() {
        ItemStack swiftness = PotionContents.createItemStack(Items.POTION, Potions.SWIFTNESS);
        ItemStack healing = PotionContents.createItemStack(Items.POTION, Potions.HEALING);
        assertTrue(FilterMatch.matches(swiftness, PotionContents.createItemStack(Items.POTION, Potions.SWIFTNESS)));
        assertFalse(FilterMatch.matches(swiftness, healing));
        assertFalse(FilterMatch.matches(swiftness, PotionContents.createItemStack(Items.SPLASH_POTION, Potions.SWIFTNESS)));
    }

    @Test
    void dyeMatters() {
        ItemStack red = new ItemStack(Items.LEATHER_HELMET);
        red.set(DataComponents.DYED_COLOR, new DyedItemColor(0xFF0000));
        ItemStack blue = new ItemStack(Items.LEATHER_HELMET);
        blue.set(DataComponents.DYED_COLOR, new DyedItemColor(0x0000FF));
        assertTrue(FilterMatch.matches(red, red.copy()));
        assertFalse(FilterMatch.matches(red, blue));
    }
}
