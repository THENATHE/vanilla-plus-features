package com.thenathe.vanillaplus.chalk.item;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

import java.util.Optional;

/**
 * Chalk is an ordinary vanilla item with a few data components, so unmodded clients can hold it.
 *
 * <p>The base is the flower banner pattern: it does nothing when used, is never a crafting
 * ingredient, and stacks to one already. Removing its banner-pattern component keeps it out of the
 * loom. The custom_data entry is what marks a stack as chalk and records its color and glow.
 */
public final class ChalkItems {
    public static final Item BASE_ITEM = Items.FLOWER_BANNER_PATTERN;
    /** Uses per stick, as in Chalk. */
    public static final int DURABILITY = 64;
    public static final String DATA_KEY = "vanilla_chalk";

    private ChalkItems() {
    }

    public static ItemStack create(ChalkVariant variant) {
        ItemStack stack = new ItemStack(BASE_ITEM);
        stack.set(DataComponents.MAX_DAMAGE, DURABILITY);
        stack.set(DataComponents.DAMAGE, 0);
        applyVariant(stack, variant);
        return stack;
    }

    /**
     * Turns a stack into the given variant, or switches an existing chalk to it. Durability, custom
     * name, enchantments and any other data on the stack are left alone.
     */
    public static void applyVariant(ItemStack stack, ChalkVariant variant) {
        stack.set(DataComponents.ITEM_MODEL, variant.itemModel());
        stack.set(DataComponents.ITEM_NAME, variant.itemName());
        stack.set(DataComponents.MAX_STACK_SIZE, 1);
        stack.remove(DataComponents.PROVIDES_BANNER_PATTERNS);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.put(DATA_KEY, variantTag(variant)));
    }

    public static boolean isChalk(ItemStack stack) {
        return variant(stack).isPresent();
    }

    public static Optional<ChalkVariant> variant(ItemStack stack) {
        if (stack.isEmpty() || !stack.is(BASE_ITEM)) {
            return Optional.empty();
        }
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) {
            return Optional.empty();
        }
        return data.copyTag().getCompound(DATA_KEY).map(ChalkItems::readVariant);
    }

    static CompoundTag variantTag(ChalkVariant variant) {
        CompoundTag tag = new CompoundTag();
        tag.putString("color", variant.color().getSerializedName());
        tag.putBoolean("glow", variant.glow());
        return tag;
    }

    private static ChalkVariant readVariant(CompoundTag tag) {
        DyeColor color = DyeColor.byName(tag.getStringOr("color", "white"), DyeColor.WHITE);
        return new ChalkVariant(color, tag.getBooleanOr("glow", false));
    }
}
