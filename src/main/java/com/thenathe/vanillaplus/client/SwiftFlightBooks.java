package com.thenathe.vanillaplus.client;

import com.thenathe.vanillaplus.features.TemperTakeover;
import com.thenathe.vanillaplus.pets.SwiftFlight;
import java.util.Set;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/** Takes books of Swift Flight out of the creative menu and its search where the enchantment is left to Temper. */
final class SwiftFlightBooks {
    private SwiftFlightBooks() {
    }

    static void register() {
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register(output -> {
            if (leftToTemper()) {
                output.getDisplayStacks().removeIf(SwiftFlightBooks::isOne);
                output.getSearchTabStacks().removeIf(SwiftFlightBooks::isOne);
            }
        });
    }

    private static boolean leftToTemper() {
        Set<TemperTakeover.Feature> left = Minecraft.getInstance().getConnection() == null ? TemperTakeover.leftToTemper() : ClientState.leftToTemper();
        return left.contains(TemperTakeover.Feature.SWIFT_FLIGHT);
    }

    private static boolean isOne(ItemStack stack) {
        return stack.is(Items.ENCHANTED_BOOK) && EnchantmentHelper.getEnchantmentsForCrafting(stack).keySet().stream()
                .anyMatch(enchantment -> enchantment.is(SwiftFlight.ID));
    }
}
