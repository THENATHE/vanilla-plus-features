package com.thenathe.vanillaplus.catchup.model;

import com.thenathe.vanillaplus.catchup.RandomTicks;
import java.util.random.RandomGenerator;

/**
 * A sheep eating grass, as vanilla's eat-grass goal runs it. The goal is looked at every other tick and starts with
 * chance 1/25 for a lamb and 1/500 for a grown sheep. Once started it eats 34 ticks later and ends 4 ticks after
 * that, and the next look is 2 ticks on. A meal regrows a sheared sheep's wool, and gives a lamb a minute of growing
 * up.
 *
 * <p>Two things vanilla does are not modelled: a sheep busy with something more important (fleeing, following its
 * mother, being tempted) can't start eating, so real sheep eat a little less often than this; and a sheep wanders to
 * find grass, so this assumes the pasture doesn't run out.
 */
public final class Grazing {
    public static final int TICKS_BETWEEN_LOOKS = 2;
    public static final int LAMB_CHANCE_IN = 25;
    public static final int ADULT_CHANCE_IN = 500;
    public static final int TICKS_TO_MEAL = 34;
    public static final int TICKS_OF_GOAL = 38;
    public static final int AGE_PER_LAMB_MEAL = 60 * 20;
    /** A lamb grows up in about twenty meals; this only bounds the loop. */
    private static final int MOST_MEALS = 64;

    private Grazing() {
    }

    /**
     * @param lambMeals meals eaten while still a lamb, each a minute of growing up
     * @param grownMeal whether a meal was eaten as a grown sheep, which is all a grown sheep's wool needs
     */
    public record Meals(int lambMeals, boolean grownMeal) {
        public boolean any() {
            return lambMeals > 0 || grownMeal;
        }
    }

    /**
     * The meals a sheep has in {@code elapsed} ticks. A grown sheep, or a lamb whose meals can't age it, is followed
     * only to its first meal.
     *
     * @param age          its age now, negative for a lamb
     * @param agesWithTime whether a lamb also grows up by the ticks passing (false when that part of catch-up is off
     *                     or the lamb's age is locked)
     * @param mealsAgeIt   whether a lamb's meals make it older (false when its age is locked)
     */
    public static Meals meals(int age, boolean agesWithTime, boolean mealsAgeIt, long elapsed, RandomGenerator random) {
        long time = 0;
        int lambMeals = 0;
        boolean lamb = age < 0;
        while (lambMeals < MOST_MEALS) {
            long growsUpAt = Long.MAX_VALUE;
            if (lamb) {
                long ageNow = age + (agesWithTime ? time : 0) + (mealsAgeIt ? (long) lambMeals * AGE_PER_LAMB_MEAL : 0);
                if (ageNow >= 0) {
                    lamb = false;
                } else if (agesWithTime) {
                    growsUpAt = time - ageNow;
                }
            }
            long looks = RandomTicks.drawsUntilSuccess(1.0 / (lamb ? LAMB_CHANCE_IN : ADULT_CHANCE_IN), random);
            long start = time + looks * TICKS_BETWEEN_LOOKS;
            if (lamb && start >= growsUpAt) {
                // Grown up before the goal started; the wait starts over with a grown sheep's chance.
                time = growsUpAt;
                lamb = false;
                continue;
            }
            long mealAt = start + TICKS_TO_MEAL;
            if (mealAt > elapsed) {
                break;
            }
            if (!lamb || mealAt >= growsUpAt) {
                return new Meals(lambMeals, true);
            }
            lambMeals++;
            if (!mealsAgeIt) {
                // A meal that can't age the lamb only regrows wool, which one meal does.
                break;
            }
            time = start + TICKS_OF_GOAL;
        }
        return new Meals(lambMeals, false);
    }
}
