package com.thenathe.vanillaplus.hoppers;

import java.util.List;
import java.util.Objects;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;

/**
 * Whether an item matches a filter hopper's filter item: the same item, plus whichever identifying data the filter
 * item carries beyond its item's defaults. A plain diamond sword lets every diamond sword through; a sword enchanted
 * with Sharpness V lets only swords with exactly those enchantments through. Damage is always ignored, so worn
 * gear matches as well as new.
 */
public final class FilterMatch {
    /** The data that tells otherwise identical items apart for filtering. Anything else, damage included, is ignored. */
    static final List<DataComponentType<?>> IDENTIFYING = List.of(
            DataComponents.ENCHANTMENTS,
            DataComponents.STORED_ENCHANTMENTS,
            DataComponents.POTION_CONTENTS,
            DataComponents.CUSTOM_NAME,
            DataComponents.DYED_COLOR,
            DataComponents.TRIM);

    private FilterMatch() {
    }

    public static boolean matches(ItemStack filter, ItemStack candidate) {
        if (!ItemStack.isSameItem(filter, candidate)) {
            return false;
        }
        for (DataComponentType<?> type : IDENTIFYING) {
            Object wanted = filter.get(type);
            if (wanted == null || wanted.equals(filter.getPrototype().get(type))) {
                continue;
            }
            if (!Objects.equals(wanted, candidate.get(type))) {
                return false;
            }
        }
        return true;
    }
}
