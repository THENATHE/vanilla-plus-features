package com.thenathe.vanillaplus.chalk.item;

import com.mojang.serialization.MapCodec;
import com.thenathe.vanillaplus.chalk.Chalk;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * Recolors chalk and makes it glow, in any crafting grid: one chalk, plus a dye, a glow ink sac, or
 * both. The dye replaces the color rather than mixing with it, glowing chalk stays glowing, and the
 * stick keeps its wear, name and anything else it carries. Nothing is repaired.
 */
public final class ChalkConversionRecipe extends CustomRecipe {
    public static final ChalkConversionRecipe INSTANCE = new ChalkConversionRecipe();
    public static final RecipeSerializer<ChalkConversionRecipe> SERIALIZER = new RecipeSerializer<>(
            MapCodec.unit(INSTANCE), StreamCodec.<RegistryFriendlyByteBuf, ChalkConversionRecipe>unit(INSTANCE));

    private ChalkConversionRecipe() {
    }

    private record Ingredients(ItemStack chalk, ChalkVariant variant, DyeColor dye, boolean glowInk) {
        ChalkVariant result() {
            ChalkVariant result = variant;
            if (dye != null) {
                result = result.withColor(dye);
            }
            return glowInk ? result.glowing() : result;
        }
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        if (!Chalk.enabled()) {
            return false;
        }
        Ingredients ingredients = read(input);
        // A conversion that changes nothing would only eat the dye or ink.
        return ingredients != null && !ingredients.result().equals(ingredients.variant());
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        Ingredients ingredients = read(input);
        if (ingredients == null) {
            return ItemStack.EMPTY;
        }
        ItemStack result = ingredients.chalk().copyWithCount(1);
        ChalkItems.applyVariant(result, ingredients.result());
        return result;
    }

    @Override
    public RecipeSerializer<ChalkConversionRecipe> getSerializer() {
        return SERIALIZER;
    }

    /** One chalk, at most one dye, at most one glow ink sac and nothing else; null otherwise. */
    private static Ingredients read(CraftingInput input) {
        ItemStack chalk = null;
        ChalkVariant variant = null;
        DyeColor dye = null;
        boolean glowInk = false;
        for (int slot = 0; slot < input.size(); slot++) {
            ItemStack stack = input.getItem(slot);
            if (stack.isEmpty()) {
                continue;
            }
            ChalkVariant stackVariant = ChalkItems.variant(stack).orElse(null);
            if (stackVariant != null) {
                if (chalk != null) {
                    return null;
                }
                chalk = stack;
                variant = stackVariant;
            } else if (stack.is(Items.GLOW_INK_SAC)) {
                if (glowInk) {
                    return null;
                }
                glowInk = true;
            } else if (stack.is(ItemTags.DYES) && stack.has(DataComponents.DYE)) {
                if (dye != null) {
                    return null;
                }
                dye = stack.get(DataComponents.DYE);
            } else {
                return null;
            }
        }
        if (chalk == null || (dye == null && !glowInk)) {
            return null;
        }
        return new Ingredients(chalk, variant, dye, glowInk);
    }
}
