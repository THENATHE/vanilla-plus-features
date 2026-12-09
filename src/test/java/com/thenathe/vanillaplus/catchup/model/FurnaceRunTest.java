package com.thenathe.vanillaplus.catchup.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class FurnaceRunTest {
    /** A furnace's slots as plain counts: one ingredient type, one fuel type, a result stack with a limit. */
    static final class Slots implements FurnaceRun.Slots {
        int ingredients;
        boolean recipe = true;
        int cookingTime = 200;
        int results;
        int resultLimit = 64;
        int fuels;
        int burnDuration = 1600;
        float fuelSpeed = 1.0F;
        /** The fuel leaves a bucket behind when the last one is used, like a lava bucket. */
        boolean leavesBucket;
        boolean bucket;
        int recipesUsed;

        Slots copy() {
            Slots copy = new Slots();
            copy.ingredients = ingredients;
            copy.recipe = recipe;
            copy.cookingTime = cookingTime;
            copy.results = results;
            copy.resultLimit = resultLimit;
            copy.fuels = fuels;
            copy.burnDuration = burnDuration;
            copy.fuelSpeed = fuelSpeed;
            copy.leavesBucket = leavesBucket;
            copy.bucket = bucket;
            copy.recipesUsed = recipesUsed;
            return copy;
        }

        String describe() {
            return "ingredients=" + ingredients + " results=" + results + " fuels=" + fuels + " bucket=" + bucket
                    + " recipesUsed=" + recipesUsed;
        }

        @Override
        public boolean hasIngredient() {
            return ingredients > 0;
        }

        @Override
        public boolean hasRecipe() {
            return recipe;
        }

        @Override
        public boolean canSmelt() {
            return results + 1 <= resultLimit;
        }

        @Override
        public int recipeCookingTime() {
            return cookingTime;
        }

        @Override
        public void smeltOne() {
            ingredients--;
            results++;
            recipesUsed++;
        }

        @Override
        public boolean hasFuel() {
            return fuels > 0 || bucket;
        }

        @Override
        public int burnDuration() {
            return bucket ? 0 : burnDuration;
        }

        @Override
        public float fuelSpeedMultiplier() {
            return bucket ? 1.0F : fuelSpeed;
        }

        @Override
        public void consumeFuel() {
            fuels--;
            if (fuels == 0 && leavesBucket) {
                bucket = true;
            }
        }
    }

    static FurnaceRun furnace(Slots slots, int lit, int litTotal, int cooking, int cookingTotal, float speed) {
        return new FurnaceRun(slots, lit, litTotal, cooking, cookingTotal, speed);
    }

    static String state(FurnaceRun run, Slots slots) {
        return "lit=" + run.litTimeRemaining + "/" + run.litTotalTime + " cooking=" + run.cookingTimer + "/"
                + run.cookingTotalTime + " speed=" + run.speedMultiplier + " " + slots.describe();
    }

    /** A furnace in a random state, with a random number of ticks to run it. */
    record Case(Slots slots, int lit, int cooking, int cookingTotal, float speed, int ticks) {
        static final int[] COOKING_TIMES = {0, 1, 7, 100, 200};
        static final int[] BURN_DURATIONS = {0, 1, 50, 300, 1600, 20_000};
        static final float[] SPEEDS = {0.0F, 0.5F, 1.0F, 2.0F, 3.0F};

        static Case random(SplittableRandom random) {
            Slots slots = new Slots();
            slots.ingredients = random.nextInt(12);
            slots.recipe = random.nextInt(8) != 0;
            slots.cookingTime = COOKING_TIMES[random.nextInt(COOKING_TIMES.length)];
            slots.resultLimit = 64;
            slots.results = 56 + random.nextInt(9);
            slots.fuels = random.nextInt(4);
            slots.burnDuration = BURN_DURATIONS[random.nextInt(BURN_DURATIONS.length)];
            slots.fuelSpeed = SPEEDS[random.nextInt(SPEEDS.length)];
            slots.leavesBucket = random.nextBoolean();
            int lit = random.nextInt(4) == 0 ? 0 : random.nextInt(400);
            int cookingTotal = random.nextInt(4) == 0 ? 0 : random.nextInt(300);
            int cooking = random.nextInt(320);
            float speed = SPEEDS[random.nextInt(SPEEDS.length)];
            int ticks = random.nextInt(6_000);
            return new Case(slots, lit, cooking, cookingTotal, speed, ticks);
        }

        FurnaceRun furnace(Slots onSlots) {
            return FurnaceRunTest.furnace(onSlots, lit, lit, cooking, cookingTotal, speed);
        }

        /** The same furnace ticked one tick at a time, the way vanilla does. */
        String ticked() {
            Slots ticked = slots.copy();
            FurnaceRun reference = furnace(ticked);
            for (int tick = 0; tick < ticks; tick++) {
                reference.tick();
            }
            return state(reference, ticked);
        }

        String start(int round) {
            return "round " + round + " from " + state(furnace(slots), slots) + " over " + ticks + " ticks";
        }
    }

    @Test
    void jumpingMatchesTickingForRandomFurnaces() {
        SplittableRandom random = new SplittableRandom(51);
        for (int round = 0; round < 20_000; round++) {
            Case furnace = Case.random(random);
            Slots jumped = furnace.slots().copy();
            FurnaceRun run = furnace.furnace(jumped);
            run.run(furnace.ticks());
            assertEquals(furnace.ticked(), state(run, jumped), furnace.start(round));
        }
    }

    /**
     * A run broken off at random points and picked up again from the furnace's fields, with a few of vanilla's own
     * ticks in between as a loaded furnace gets, ends the same as ticking straight through.
     */
    @Test
    void splitRunsMatchTickingForRandomFurnaces() {
        SplittableRandom random = new SplittableRandom(52);
        for (int round = 0; round < 20_000; round++) {
            Case furnace = Case.random(random);
            Slots split = furnace.slots().copy();
            FurnaceRun run = furnace.furnace(split);
            long left = furnace.ticks();
            int parts = 0;
            while (left > 0) {
                int[] stepsUntilStop = {random.nextInt(4)};
                left = run.run(left, () -> stepsUntilStop[0]-- <= 0);
                if (left > 0) {
                    parts++;
                    run = resumed(run, split);
                    int liveTicks = (int) Math.min(left, random.nextInt(3));
                    for (int tick = 0; tick < liveTicks; tick++) {
                        run.tick();
                    }
                    left -= liveTicks;
                    run = resumed(run, split);
                }
            }
            assertEquals(furnace.ticked(), state(run, split), furnace.start(round) + " in " + (parts + 1) + " parts");
        }
    }

    /** A new run from the fields a block entity would hold, as the next tick's catch-up starts. */
    private static FurnaceRun resumed(FurnaceRun run, Slots slots) {
        return furnace(slots, run.litTimeRemaining, run.litTotalTime, run.cookingTimer, run.cookingTotalTime,
                run.speedMultiplier);
    }

    @Test
    void storedProgressDoesNotSmeltANewItemInstantly() {
        // Public reports #3 and #38: progress kept from before let an item added later smelt at once.
        Slots slots = new Slots();
        slots.ingredients = 1;
        slots.fuels = 1;
        FurnaceRun run = furnace(slots, 0, 0, 0, 200, 1.0F);
        run.run(1);
        assertEquals(0, slots.results);
        run.run(198);
        assertEquals(0, slots.results, "199 of 200 ticks");
        run.run(1);
        assertEquals(1, slots.results);
    }

    @Test
    void cooledProgressIsLostAtTheVanillaRate() {
        Slots slots = new Slots();
        slots.ingredients = 1;
        FurnaceRun run = furnace(slots, 0, 0, 150, 200, 1.0F);
        run.run(50);
        assertEquals(50, run.cookingTimer, "two ticks of progress lost per tick without fuel");
        run.run(10_000);
        assertEquals(0, run.cookingTimer);
    }

    @Test
    void experienceIsOwedForEverySmeltedItem() {
        // Public report #17: no experience for items smelted while away.
        Slots slots = new Slots();
        slots.ingredients = 10;
        slots.fuels = 2;
        FurnaceRun run = furnace(slots, 0, 0, 0, 200, 1.0F);
        run.run(24_000);
        assertEquals(10, slots.results);
        assertEquals(10, slots.recipesUsed);
        assertEquals(10, run.smelted());
    }

    @Test
    void stopsExactlyWhenInputFuelOrRoomRunsOut() {
        // Public report #7: off-by-one stops.
        Slots fuelLimited = new Slots();
        fuelLimited.ingredients = 64;
        fuelLimited.fuels = 1;
        furnace(fuelLimited, 0, 0, 0, 200, 1.0F).run(72_000);
        assertEquals(8, fuelLimited.results, "one coal smelts eight");

        Slots roomLimited = new Slots();
        roomLimited.ingredients = 64;
        roomLimited.fuels = 64;
        roomLimited.results = 60;
        furnace(roomLimited, 0, 0, 0, 200, 1.0F).run(72_000);
        assertEquals(64, roomLimited.results);
        assertEquals(60, roomLimited.ingredients);

        Slots inputLimited = new Slots();
        inputLimited.ingredients = 3;
        inputLimited.fuels = 64;
        FurnaceRun run = furnace(inputLimited, 0, 0, 0, 200, 1.0F);
        run.run(72_000);
        assertEquals(3, inputLimited.results);
        assertEquals(63, inputLimited.fuels, "only the one fuel it needed");
        assertFalse(run.isLit());
    }

    @Test
    void aZeroCookingTimeOrSpeedDoesNotDivideByZero() {
        // Public report (0.2.1): a divide-by-zero.
        Slots instant = new Slots();
        instant.ingredients = 5;
        instant.fuels = 1;
        instant.cookingTime = 0;
        furnace(instant, 0, 0, 0, 0, 1.0F).run(100);
        assertEquals(5, instant.results);

        Slots stalled = new Slots();
        stalled.ingredients = 5;
        stalled.fuels = 1;
        stalled.fuelSpeed = 0.0F;
        FurnaceRun run = furnace(stalled, 0, 0, 10, 200, 1.0F);
        run.run(1_000);
        assertEquals(200, run.cookingTotalTime, "a speed of 0 falls back to the recipe's own time");
        assertTrue(stalled.results > 0);
    }

    @Test
    void aLavaBucketsBucketIsNotBurnt() {
        Slots slots = new Slots();
        slots.ingredients = 200;
        slots.resultLimit = 1_000;
        slots.fuels = 1;
        slots.burnDuration = 20_000;
        slots.leavesBucket = true;
        FurnaceRun run = furnace(slots, 0, 0, 0, 200, 1.0F);
        run.run(72_000);
        assertEquals(100, slots.results);
        assertTrue(slots.bucket);
        assertEquals(1, run.fuelsUsed());
    }
}
