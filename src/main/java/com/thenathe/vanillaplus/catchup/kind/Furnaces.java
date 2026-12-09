package com.thenathe.vanillaplus.catchup.kind;

import com.thenathe.vanillaplus.catchup.Window;
import com.thenathe.vanillaplus.catchup.model.FurnaceRun;
import com.thenathe.vanillaplus.config.ServerConfig;
import com.thenathe.vanillaplus.mixin.catchup.FurnaceAccessor;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Furnaces, blast furnaces and smokers, run forward exactly (see {@link FurnaceRun}) on their own items, with the
 * game's own recipe lookup, fuel values and item moves. Smelted items owe their experience as they would have,
 * paid when a player takes the output. Hoppers next to the furnace are not run, so a furnace only works through
 * what it holds.
 */
final class Furnaces implements BlockEntityKind {
    private static final int INGREDIENT_SLOT = 0;
    private static final int FUEL_SLOT = 1;

    @Override
    public boolean isEnabled(ServerConfig config) {
        return config.catchUpFurnaces;
    }

    @Override
    public boolean covers(BlockEntity blockEntity) {
        return blockEntity instanceof AbstractFurnaceBlockEntity;
    }

    @Override
    public long catchUp(Window window, BlockEntity blockEntity, long ticks, BooleanSupplier stop) {
        AbstractFurnaceBlockEntity furnace = (AbstractFurnaceBlockEntity) blockEntity;
        FurnaceAccessor state = (FurnaceAccessor) furnace;
        ServerLevel level = window.level();
        FurnaceRun run = new FurnaceRun(new Slots(level, furnace), state.vanillaPlus$litTimeRemaining(),
                state.vanillaPlus$litTotalTime(), state.vanillaPlus$cookingTimer(), state.vanillaPlus$cookingTotalTime(),
                state.vanillaPlus$speedMultiplier());
        boolean wasLit = run.isLit();
        int cookingBefore = run.cookingTimer;
        long ticksLeft = run.run(ticks, stop);
        if (run.smelted() == 0 && run.fuelsUsed() == 0 && wasLit == run.isLit() && cookingBefore == run.cookingTimer
                && state.vanillaPlus$litTimeRemaining() == run.litTimeRemaining) {
            return ticksLeft;
        }
        state.vanillaPlus$setLitTimeRemaining(run.litTimeRemaining);
        state.vanillaPlus$setLitTotalTime(run.litTotalTime);
        state.vanillaPlus$setCookingTimer(run.cookingTimer);
        state.vanillaPlus$setCookingTotalTime(run.cookingTotalTime);
        state.vanillaPlus$setSpeedMultiplier(run.speedMultiplier);
        BlockPos pos = furnace.getBlockPos();
        BlockState blockState = level.getBlockState(pos);
        if (blockState.hasProperty(AbstractFurnaceBlock.LIT) && blockState.getValue(AbstractFurnaceBlock.LIT) != run.isLit()) {
            blockState = blockState.setValue(AbstractFurnaceBlock.LIT, run.isLit());
            level.setBlockAndUpdate(pos, blockState);
        }
        furnace.setChanged();
        return ticksLeft;
    }

    /** The furnace's slots, read and changed through the furnace's own code. */
    private static final class Slots implements FurnaceRun.Slots {
        private final ServerLevel level;
        private final AbstractFurnaceBlockEntity furnace;
        private final FurnaceAccessor state;
        private final NonNullList<ItemStack> items;
        /** The last recipe looked up, kept while the ingredient is the same item: a long run asks many times. */
        private Item recipeFor;
        private Optional<? extends RecipeHolder<? extends AbstractCookingRecipe>> recipe = Optional.empty();

        Slots(ServerLevel level, AbstractFurnaceBlockEntity furnace) {
            this.level = level;
            this.furnace = furnace;
            this.state = (FurnaceAccessor) furnace;
            this.items = state.vanillaPlus$items();
        }

        private SingleRecipeInput input() {
            return new SingleRecipeInput(items.get(INGREDIENT_SLOT));
        }

        private Optional<? extends RecipeHolder<? extends AbstractCookingRecipe>> recipe() {
            Item ingredient = items.get(INGREDIENT_SLOT).getItem();
            if (ingredient != recipeFor) {
                recipe = lookUp(state.vanillaPlus$quickCheck());
                recipeFor = ingredient;
            }
            return recipe;
        }

        private <T extends AbstractCookingRecipe> Optional<RecipeHolder<T>> lookUp(RecipeManager.CachedCheck<SingleRecipeInput, T> check) {
            return check.getRecipeFor(input(), level);
        }

        private ItemStack result(RecipeHolder<? extends AbstractCookingRecipe> recipe) {
            return recipe.value().assemble(input());
        }

        @Override
        public boolean hasIngredient() {
            return !items.get(INGREDIENT_SLOT).isEmpty();
        }

        @Override
        public boolean hasRecipe() {
            return recipe().isPresent();
        }

        @Override
        public boolean canSmelt() {
            return recipe().map(recipe -> {
                ItemStack result = result(recipe);
                return !result.isEmpty() && FurnaceAccessor.vanillaPlus$canBurn(items, furnace.getMaxStackSize(), result);
            }).orElse(false);
        }

        @Override
        public int recipeCookingTime() {
            return recipe().map(recipe -> recipe.value().cookingTime()).orElse(0);
        }

        @Override
        public void smeltOne() {
            recipe().ifPresent(recipe -> {
                FurnaceAccessor.vanillaPlus$burn(items, items.get(INGREDIENT_SLOT), result(recipe));
                furnace.setRecipeUsed(recipe);
            });
        }

        @Override
        public boolean hasFuel() {
            return !items.get(FUEL_SLOT).isEmpty();
        }

        @Override
        public int burnDuration() {
            return state.vanillaPlus$burnDuration(level, items.get(FUEL_SLOT));
        }

        @Override
        public float fuelSpeedMultiplier() {
            return state.vanillaPlus$fuelSpeedMultiplier(level, items.get(FUEL_SLOT));
        }

        @Override
        public void consumeFuel() {
            FurnaceAccessor.vanillaPlus$consumeFuel(level, furnace.getBlockPos(), items, items.get(FUEL_SLOT));
        }
    }
}
