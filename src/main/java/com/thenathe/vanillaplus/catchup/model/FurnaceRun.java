package com.thenathe.vanillaplus.catchup.model;

import java.util.function.BooleanSupplier;

/**
 * A furnace, blast furnace or smoker run forward by any number of ticks, with exactly the result vanilla's tick would
 * give: the same items smelted, fuel burnt, progress kept or lost, and the same experience owed.
 *
 * <p>{@link #tick} is vanilla's furnace tick written out against {@link Slots}. {@link #run} gives the same result
 * as calling it once per tick, but jumps over the stretches where only counters move (a fuel burning down, an item
 * cooking) and stops early once nothing can change any more, so a three-day run costs a step per item and per fuel
 * rather than one per tick.
 */
public final class FurnaceRun {
    /** Cooking progress cools by this much a tick while a furnace is out. */
    public static final int COOL_PER_TICK = 2;

    /** The furnace's items, seen the way its tick needs them. */
    public interface Slots {
        boolean hasIngredient();

        /** Whether the ingredient has a recipe in this furnace. Nothing at all happens to an ingredient without one. */
        boolean hasRecipe();

        /** Whether the recipe's result isn't empty and one more fits the result slot. */
        boolean canSmelt();

        /** The recipe's cooking time, before the fuel's speed. */
        int recipeCookingTime();

        /** Moves one ingredient into the result slot and records the recipe for experience. */
        void smeltOne();

        boolean hasFuel();

        /** How long the fuel item in the slot burns; asked each time one is lit, as vanilla does. */
        int burnDuration();

        float fuelSpeedMultiplier();

        /** Uses up one fuel item, leaving its remainder (a lava bucket's bucket) as vanilla does. */
        void consumeFuel();
    }

    private final Slots slots;
    public int litTimeRemaining;
    public int litTotalTime;
    public int cookingTimer;
    public int cookingTotalTime;
    public float speedMultiplier;
    private int smelted;
    private int fuelsUsed;
    private boolean lightingFailed;

    public FurnaceRun(Slots slots, int litTimeRemaining, int litTotalTime, int cookingTimer, int cookingTotalTime,
                      float speedMultiplier) {
        this.slots = slots;
        this.litTimeRemaining = litTimeRemaining;
        this.litTotalTime = litTotalTime;
        this.cookingTimer = cookingTimer;
        this.cookingTotalTime = cookingTotalTime;
        this.speedMultiplier = speedMultiplier;
    }

    public int smelted() {
        return smelted;
    }

    public int fuelsUsed() {
        return fuelsUsed;
    }

    public boolean isLit() {
        return litTimeRemaining > 0;
    }

    /** Runs the furnace forward by {@code ticks}. */
    public void run(long ticks) {
        run(ticks, () -> false);
    }

    /**
     * Runs the furnace forward by up to {@code ticks}, asking {@code stop} after each step (an item, a fuel, or a
     * single tick) whether to break off. Returns the ticks not yet run, 0 when done. A furnace stopped part-way can
     * be picked up later by a new run from the fields it was left with: the result is the same as one run.
     */
    public long run(long ticks, BooleanSupplier stop) {
        long remaining = ticks;
        while (remaining > 0) {
            if (litTimeRemaining > 1) {
                remaining -= burnDown(remaining);
                if (remaining > 0 && stop.getAsBoolean()) {
                    return remaining;
                }
                continue;
            }
            int cookingBefore = cookingTimer;
            int cookingTotalBefore = cookingTotalTime;
            float speedBefore = speedMultiplier;
            tick();
            remaining--;
            boolean unchanged = cookingTimer == cookingBefore && cookingTotalTime == cookingTotalBefore
                    && speedMultiplier == speedBefore;
            if (litTimeRemaining == 0 && isSettled(unchanged)) {
                // Out, and nothing will light it again: the progress only cools from here.
                if (cookingTimer > 0 && !(slots.hasFuel() && slots.hasIngredient())) {
                    long cooled = cookingTimer - COOL_PER_TICK * remaining;
                    cookingTimer = (int) Math.clamp(cooled, 0, Math.max(0, cookingTotalTime));
                }
                return 0;
            }
            if (remaining > 0 && stop.getAsBoolean()) {
                return remaining;
            }
        }
        return 0;
    }

    /**
     * Jumps over ticks in which the fuel keeps burning: at most up to the tick it would go out on, and when cooking,
     * up to the tick the item is done. Returns the ticks used.
     */
    private long burnDown(long remaining) {
        long litTicks = litTimeRemaining - 1L;
        boolean hasIngredient = slots.hasIngredient();
        if (hasIngredient && slots.hasRecipe() && slots.canSmelt()) {
            long untilSmelted = Math.max(1, (long) cookingTotalTime - cookingTimer);
            long steps = Math.min(remaining, Math.min(litTicks, untilSmelted));
            litTimeRemaining -= (int) steps;
            cookingTimer += (int) steps;
            if (cookingTimer >= cookingTotalTime) {
                finishItem();
            }
            return steps;
        }
        long steps = Math.min(remaining, litTicks);
        litTimeRemaining -= (int) steps;
        if (!hasIngredient || slots.hasRecipe()) {
            cookingTimer = 0;
        }
        return steps;
    }

    /** One tick, as vanilla's furnace tick does it. */
    public void tick() {
        boolean isLit = false;
        if (litTimeRemaining > 0) {
            litTimeRemaining--;
            isLit = litTimeRemaining > 0;
        }
        lightingFailed = false;
        boolean hasIngredient = slots.hasIngredient();
        boolean hasFuel = slots.hasFuel();
        if (isLit || hasFuel && hasIngredient) {
            if (!hasIngredient) {
                cookingTimer = 0;
            } else if (slots.hasRecipe()) {
                if (!slots.canSmelt()) {
                    cookingTimer = 0;
                    return;
                }
                if (!isLit) {
                    isLit = light();
                }
                if (isLit) {
                    cookingTimer++;
                    if (cookingTimer >= cookingTotalTime) {
                        finishItem();
                    }
                } else {
                    cookingTimer = 0;
                }
            }
        } else if (cookingTimer > 0) {
            cookingTimer = Math.clamp(cookingTimer - COOL_PER_TICK, 0, Math.max(0, cookingTotalTime));
        }
    }

    private boolean light() {
        int burnDuration = slots.burnDuration();
        litTimeRemaining = burnDuration;
        litTotalTime = burnDuration;
        speedMultiplier = slots.fuelSpeedMultiplier();
        if (cookingTotalTime > 0 && cookingTimer < cookingTotalTime) {
            // A new fuel can cook faster or slower; the item keeps the same share of its progress.
            float completion = (float) cookingTimer / cookingTotalTime;
            cookingTotalTime = totalCookTime();
            cookingTimer = (int) Math.ceil(completion * cookingTotalTime);
        }
        if (burnDuration <= 0) {
            lightingFailed = true;
            return false;
        }
        slots.consumeFuel();
        fuelsUsed++;
        return true;
    }

    private void finishItem() {
        cookingTimer = 0;
        cookingTotalTime = totalCookTime();
        slots.smeltOne();
        smelted++;
    }

    private int totalCookTime() {
        int cookingTime = slots.recipeCookingTime();
        return speedMultiplier > 0.0F ? (int) Math.ceil(cookingTime / speedMultiplier) : cookingTime;
    }

    /**
     * With the fuel out: whether every later tick is the same as the last, apart from cooling.
     *
     * @param unchanged whether the last tick left the cooking progress, its total and the speed as they were
     */
    private boolean isSettled(boolean unchanged) {
        if (!slots.hasFuel() || !slots.hasIngredient() || !slots.hasRecipe() || !slots.canSmelt()) {
            return true;
        }
        // A fuel slot holding something that doesn't burn (the bucket a lava bucket leaves) never lights, but each
        // try resets the progress and may rescale its total once more before it stops changing.
        return lightingFailed && unchanged;
    }
}
