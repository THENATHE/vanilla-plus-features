package com.thenathe.vanillaplus.catchup.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.thenathe.vanillaplus.catchup.SameDistribution;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class GrazingTest {
    @Test
    void aLambMatchesTheGoalTickByTick() {
        compare(-24_000, true, true, 30_000, 41);
    }

    @Test
    void aLockedLambStaysALamb() {
        compare(-24_000, false, false, 30_000, 43);
    }

    @Test
    void anAdultMatchesTheGoalTickByTick() {
        compare(0, true, true, 2_000, 45);
    }

    private static void compare(int age, boolean agesWithTime, boolean mealsAgeIt, long elapsed, long seed) {
        SplittableRandom modelRandom = new SplittableRandom(seed);
        SplittableRandom bruteRandom = new SplittableRandom(seed + 1);
        SameDistribution.assertSame(2_000, () -> {
            Grazing.Meals meals = Grazing.meals(age, agesWithTime, mealsAgeIt, elapsed, modelRandom);
            return meals.lambMeals() * 2 + (meals.grownMeal() ? 1 : 0);
        }, () -> bruteForce(age, agesWithTime, mealsAgeIt, elapsed, bruteRandom));
    }

    /** The eat-grass goal run one tick at a time: a look every other tick while idle, a meal 34 ticks into eating. */
    static int bruteForce(int startAge, boolean agesWithTime, boolean mealsAgeIt, long elapsed, SplittableRandom random) {
        long age = startAge;
        int lambMeals = 0;
        long nextLook = Grazing.TICKS_BETWEEN_LOOKS;
        long eatingSince = -1;
        for (long tick = 1; tick <= elapsed; tick++) {
            if (agesWithTime && age < 0) {
                age++;
            }
            if (eatingSince < 0 && tick == nextLook) {
                int chanceIn = age < 0 ? Grazing.LAMB_CHANCE_IN : Grazing.ADULT_CHANCE_IN;
                if (random.nextInt(chanceIn) == 0) {
                    eatingSince = tick;
                } else {
                    nextLook = tick + Grazing.TICKS_BETWEEN_LOOKS;
                }
            }
            if (eatingSince >= 0 && tick == eatingSince + Grazing.TICKS_TO_MEAL) {
                if (age >= 0) {
                    return lambMeals * 2 + 1;
                }
                lambMeals++;
                if (!mealsAgeIt) {
                    return 2;
                }
                age = Math.min(0, age + Grazing.AGE_PER_LAMB_MEAL);
            }
            if (eatingSince >= 0 && tick == eatingSince + Grazing.TICKS_OF_GOAL) {
                eatingSince = -1;
                nextLook = tick + Grazing.TICKS_BETWEEN_LOOKS;
            }
        }
        return lambMeals * 2;
    }

    @Test
    void tooShortForAMealMeansNoMeal() {
        Grazing.Meals meals = Grazing.meals(-1000, true, true, Grazing.TICKS_TO_MEAL, new SplittableRandom(47));
        assertFalse(meals.any());
    }

    @Test
    void aLongStayAlmostAlwaysRegrowsWool() {
        SplittableRandom random = new SplittableRandom(48);
        int regrown = 0;
        for (int i = 0; i < 1_000; i++) {
            if (Grazing.meals(0, true, true, 3 * 24_000, random).grownMeal()) {
                regrown++;
            }
        }
        // An adult looks 36,000 times in three days at 1 in 500; missing every time has a chance of about e^-72.
        assertEquals(1_000, regrown);
        assertTrue(Grazing.meals(-1, true, true, 3 * 24_000, random).any());
    }
}
