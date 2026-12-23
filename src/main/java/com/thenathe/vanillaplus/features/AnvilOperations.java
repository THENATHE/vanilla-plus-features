package com.thenathe.vanillaplus.features;

import com.thenathe.vanillaplus.config.ServerConfig;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/**
 * The anvil's extra operations, checked in this order: chestplate and elytra attach; an item and netherite scrap
 * clear the repair cost. After those, vanilla runs, with diamonds accepted for netherite repairs and no repair
 * cost added for a repair that adds no enchantments. All but the elytra is left to Temper where that is in charge.
 */
public final class AnvilOperations {
    /** A matched operation: the result, its level cost, and how many of the right-hand item it uses. */
    public record Operation(ItemStack result, int cost) {
    }

    private AnvilOperations() {
    }

    public static Operation match(ItemStack input, ItemStack addition, HolderLookup.Provider registries) {
        if (ArmoredElytra.canAttach(input, addition)) {
            ItemStack armored = ArmoredElytra.attach(input, addition, registries);
            return armored.isEmpty() ? null : new Operation(armored, ServerConfig.get().armoredElytraCost);
        }
        if (TemperTakeover.Feature.CLEAR_COST.isActive() && addition.is(Items.NETHERITE_SCRAP) && GrindstoneOperations.isWorked(input)) {
            return new Operation(GrindstoneOperations.penaltyFree(input), ServerConfig.get().penaltyResetCost);
        }
        return null;
    }

    /** Combining with an armored chestplate on the right would throw its elytra away, so vanilla is refused. */
    public static boolean blocksVanilla(ItemStack addition) {
        return ArmoredElytra.isArmored(addition);
    }

    /**
     * True when vanilla's anvil should leave the repair cost alone: a repair with material, or two of the same
     * item combined for durability without gaining or raising any enchantment.
     */
    public static boolean skipsRepairPenalty(ItemStack input, ItemStack addition, ItemEnchantments.Mutable combined,
                                             int materialUsed) {
        if (!TemperTakeover.Feature.KEEP_REPAIR_COST.isActive() || addition.isEmpty()) {
            return false;
        }
        if (materialUsed > 0) {
            return true;
        }
        boolean sameItemRepair = !addition.has(DataComponents.STORED_ENCHANTMENTS) && input.is(addition.getItem())
                && input.isDamageableItem();
        return sameItemRepair && combined.toImmutable().equals(EnchantmentHelper.getEnchantmentsForCrafting(input));
    }

    public static int currentRepairCost(ItemStack input) {
        return input.getOrDefault(DataComponents.REPAIR_COST, 0);
    }

    /** Anything that repairs with netherite ingots repairs with diamonds too, the same amount per item. */
    public static boolean acceptsDiamondRepair(ItemStack item, ItemStack repairItem) {
        if (!TemperTakeover.Feature.DIAMOND_REPAIR.isActive() || !repairItem.is(Items.DIAMOND)) {
            return false;
        }
        var repairable = item.get(DataComponents.REPAIRABLE);
        return repairable != null && repairable.isValidRepairItem(new ItemStack(Items.NETHERITE_INGOT));
    }
}
