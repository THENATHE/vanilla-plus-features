package com.thenathe.vanillaplus.mixin.catchup;

import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** A furnace's own state, read and written the way its tick does. */
@Mixin(AbstractFurnaceBlockEntity.class)
public interface FurnaceAccessor {
    @Accessor("items")
    NonNullList<ItemStack> vanillaPlus$items();

    @Accessor("litTimeRemaining")
    int vanillaPlus$litTimeRemaining();

    @Accessor("litTimeRemaining")
    void vanillaPlus$setLitTimeRemaining(int ticks);

    @Accessor("litTotalTime")
    int vanillaPlus$litTotalTime();

    @Accessor("litTotalTime")
    void vanillaPlus$setLitTotalTime(int ticks);

    @Accessor("cookingTimer")
    int vanillaPlus$cookingTimer();

    @Accessor("cookingTimer")
    void vanillaPlus$setCookingTimer(int ticks);

    @Accessor("cookingTotalTime")
    int vanillaPlus$cookingTotalTime();

    @Accessor("cookingTotalTime")
    void vanillaPlus$setCookingTotalTime(int ticks);

    @Accessor("speedMultiplier")
    float vanillaPlus$speedMultiplier();

    @Accessor("speedMultiplier")
    void vanillaPlus$setSpeedMultiplier(float multiplier);

    @Accessor("recipesUsed")
    Reference2IntOpenHashMap<ResourceKey<Recipe<?>>> vanillaPlus$recipesUsed();

    @Accessor("quickCheck")
    RecipeManager.CachedCheck<SingleRecipeInput, ? extends AbstractCookingRecipe> vanillaPlus$quickCheck();

    @Invoker("getBurnDuration")
    int vanillaPlus$burnDuration(ServerLevel level, ItemStack fuel);

    @Invoker("getSpeedMultiplier")
    float vanillaPlus$fuelSpeedMultiplier(ServerLevel level, ItemStack fuel);

    @Invoker("canBurn")
    static boolean vanillaPlus$canBurn(NonNullList<ItemStack> items, int maxStackSize, ItemStack result) {
        throw new AssertionError();
    }

    @Invoker("burn")
    static void vanillaPlus$burn(NonNullList<ItemStack> items, ItemStack ingredient, ItemStack result) {
        throw new AssertionError();
    }

    @Invoker("consumeFuel")
    static void vanillaPlus$consumeFuel(ServerLevel level, BlockPos pos, NonNullList<ItemStack> items, ItemStack fuel) {
        throw new AssertionError();
    }
}
