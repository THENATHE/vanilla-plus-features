package com.thenathe.vanillaplus.portable;

import com.thenathe.vanillaplus.features.TemperTakeover;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/**
 * Armour with Curse of Binding can't be put into a grindstone while it is worn, so beside Temper an amethyst shard used on
 * a placed one frees its wearer. With a grindstone in one hand and a shard in the other, a right-click in the air does the
 * same. The work itself is done in an ordinary grindstone menu nobody sees, by whatever rules Temper has for it.
 */
final class HeldGrindstone {
    /** The order in which a placed grindstone frees them, one piece for each shard. */
    private static final List<EquipmentSlot> ARMOR =
            List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);

    private HeldGrindstone() {
    }

    /** Frees one piece of the player's armour, if this is what the items in their hands are for. Sneaking skips it. */
    static boolean freesWearer(ServerPlayer player, InteractionHand hand) {
        InteractionHand other = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        ItemStack shard = player.getItemInHand(other);
        if (!TemperTakeover.grindstonesFreeWearers() || player.isSecondaryUseActive()
                || !player.getItemInHand(hand).is(Items.GRINDSTONE) || !shard.is(Items.AMETHYST_SHARD)) {
            return false;
        }
        for (EquipmentSlot slot : ARMOR) {
            ItemStack worn = player.getItemBySlot(slot);
            if (isBound(worn)) {
                return free(player, slot, worn, shard);
            }
        }
        return false;
    }

    private static boolean free(ServerPlayer player, EquipmentSlot slot, ItemStack worn, ItemStack shard) {
        GrindstoneMenu menu = new GrindstoneMenu(0, player.getInventory(), new StationMenus.AtPlayer(player));
        menu.getSlot(GrindstoneMenu.INPUT_SLOT).set(worn.copy());
        menu.getSlot(GrindstoneMenu.ADDITIONAL_SLOT).set(shard.copyWithCount(1));
        ItemStack freed = menu.getSlot(GrindstoneMenu.RESULT_SLOT).getItem().copy();
        // Nothing comes out while Temper's curse_cleanser is off.
        if (!freed.is(worn.getItem()) || isBound(freed)) {
            return false;
        }
        // Paid for first, so that the echo shard can take the place of the last amethyst shard.
        shard.consume(1, player);
        player.getInventory().setItem(slot.getIndex(Inventory.INVENTORY_SIZE), freed);
        menu.getSlot(GrindstoneMenu.RESULT_SLOT).onTake(player, freed);
        return true;
    }

    /** Looks at the item's own enchantments: a broken one holds on as well, though its enchantments do nothing. */
    private static boolean isBound(ItemStack stack) {
        return stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY).keySet().stream()
                .anyMatch(enchantment -> enchantment.value().effects().has(EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE));
    }
}
