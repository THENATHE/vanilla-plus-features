package com.thenathe.vanillaplus.features;

import com.thenathe.vanillaplus.config.ServerConfig;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Prediction;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Everything the grindstone does besides vanilla disenchanting, checked in this order:
 * <ol>
 *   <li>an armored chestplate alone: the elytra comes off;</li>
 *   <li>an item and netherite scrap: the item's repair cost goes back to 0;</li>
 *   <li>a cursed item and an amethyst shard: Binding and Vanishing are lifted;</li>
 *   <li>an enchanted item and a book: the enchantments move onto the book;</li>
 *   <li>an enchanted book and a book: one enchantment moves across;</li>
 * </ol>
 * and anything else is left to vanilla. None of these give experience. Only the first is still done here where Temper is
 * in charge (see {@link TemperTakeover}).
 */
public final class GrindstoneOperations {
    public enum Kind { DETACH_ELYTRA, RESET_PENALTY, CLEANSE, EXTRACT }

    /** A matched operation: what it shows in the result slot and what taking it uses up. */
    public record Operation(Kind kind, ItemStack result, ItemStack preview, int itemSlot, int otherSlot,
                            GrindExtraction.Match extraction) {
        public boolean sameAs(Operation other) {
            return other != null && kind == other.kind && ItemStack.matches(result, other.result)
                    && (extraction == null || other.extraction != null && extraction.cost() == other.extraction.cost());
        }
    }

    private GrindstoneOperations() {
    }

    public static Operation match(Player player, ItemStack top, ItemStack bottom) {
        Operation detach = detach(player, top, bottom);
        if (detach != null) {
            return detach;
        }
        Operation reset = resetPenalty(top, bottom);
        if (reset != null) {
            return reset;
        }
        CurseCleansing.Match cleanse = CurseCleansing.findGrindstoneMatch(top, bottom);
        if (cleanse != null) {
            ItemStack gear = cleanse.gearSlot() == 0 ? top : bottom;
            ItemStack result = CurseCleansing.createCleansedCopy(gear);
            return new Operation(Kind.CLEANSE, result, result, cleanse.gearSlot(), cleanse.shardSlot(), null);
        }
        GrindExtraction.Match extraction = GrindExtraction.match(player, top, bottom);
        if (extraction != null) {
            return new Operation(Kind.EXTRACT, extraction.output(), GrindExtraction.preview(extraction),
                    extraction.sourceSlot(), extraction.bookSlot(), extraction);
        }
        return null;
    }

    /**
     * Merging two items keeps only the first one's data, so a second armored chestplate would lose its elytra.
     * Vanilla's merge is refused when the lower slot holds one. Beside a Temper that is in charge, only what Temper
     * works on it with is let through above it: a shard, or scrap if it has a repair cost. Both keep the rest of the item.
     */
    public static boolean blocksVanillaMerge(ItemStack top, ItemStack bottom) {
        return !top.isEmpty() && ArmoredElytra.isArmored(bottom)
                && !(TemperTakeover.inCharge() && isTemperJob(top, bottom));
    }

    private static boolean isTemperJob(ItemStack top, ItemStack armored) {
        return CurseCleansing.isAmethystShard(top) || top.is(Items.NETHERITE_SCRAP) && isWorked(armored);
    }

    private static Operation detach(Player player, ItemStack top, ItemStack bottom) {
        if (!ServerConfig.get().armoredElytra) {
            return null;
        }
        int slot;
        if (ArmoredElytra.isArmored(top) && bottom.isEmpty()) {
            slot = 0;
        } else if (ArmoredElytra.isArmored(bottom) && top.isEmpty()) {
            slot = 1;
        } else {
            return null;
        }
        ItemStack armored = slot == 0 ? top : bottom;
        if (armored.getCount() != 1) {
            return null;
        }
        ArmoredElytra.Parts parts = ArmoredElytra.detach(armored, player.registryAccess());
        return parts == null ? null : new Operation(Kind.DETACH_ELYTRA, parts.chestplate(), parts.chestplate(), slot, -1, null);
    }

    private static Operation resetPenalty(ItemStack top, ItemStack bottom) {
        if (!TemperTakeover.Feature.CLEAR_COST.isActive()) {
            return null;
        }
        int itemSlot;
        if (bottom.is(Items.NETHERITE_SCRAP) && isWorked(top)) {
            itemSlot = 0;
        } else if (top.is(Items.NETHERITE_SCRAP) && isWorked(bottom)) {
            itemSlot = 1;
        } else {
            return null;
        }
        ItemStack result = penaltyFree(itemSlot == 0 ? top : bottom);
        return new Operation(Kind.RESET_PENALTY, result, result, itemSlot, 1 - itemSlot, null);
    }

    /** One item, not scrap itself, with a prior-work penalty to clear. */
    static boolean isWorked(ItemStack stack) {
        return stack.getCount() == 1 && !stack.is(Items.NETHERITE_SCRAP) && stack.getOrDefault(DataComponents.REPAIR_COST, 0) > 0;
    }

    /** A copy with no prior-work penalty and everything else, enchantments included, unchanged. */
    static ItemStack penaltyFree(ItemStack stack) {
        ItemStack result = stack.copy();
        // Every item has a default repair cost of 0. Setting that value clears the item's own entry, as vanilla's
        // grindstone does; removing the component instead would mark it as deliberately missing.
        result.set(DataComponents.REPAIR_COST, 0);
        return result;
    }

    public static boolean canTake(Player player, Operation operation) {
        return operation.kind() != Kind.EXTRACT || GrindExtraction.canAfford(player, operation.extraction());
    }

    /** Uses up the inputs of {@code operation}. The result itself has already gone to the player. */
    public static void take(Player player, Container inputs, Operation operation) {
        switch (operation.kind()) {
            case DETACH_ELYTRA -> {
                ArmoredElytra.Parts parts = ArmoredElytra.detach(inputs.getItem(operation.itemSlot()), player.registryAccess());
                inputs.setItem(operation.itemSlot(), ItemStack.EMPTY);
                if (parts != null) {
                    // Dropped at the player's feet if the inventory is full.
                    player.getInventory().placeItemBackInInventory(parts.elytra(), Prediction.SERVER_ONLY);
                }
            }
            case RESET_PENALTY -> {
                inputs.removeItem(operation.itemSlot(), 1);
                inputs.removeItem(operation.otherSlot(), 1);
            }
            case CLEANSE -> CurseCleansing.consumeAndReward(inputs, operation.itemSlot(), operation.otherSlot(), player);
            case EXTRACT -> GrindExtraction.consume(player, inputs, operation.extraction());
        }
        inputs.setChanged();
    }

    /** Which extra items the two grindstone input slots accept. */
    public static boolean acceptsExtra(ItemStack stack) {
        return TemperTakeover.Feature.GRIND_ENCHANTMENTS.isActive() && stack.is(Items.BOOK)
                || TemperTakeover.Feature.CLEAR_COST.isActive() && stack.is(Items.NETHERITE_SCRAP)
                || CurseCleansing.enabled() && stack.is(Items.AMETHYST_SHARD);
    }
}
