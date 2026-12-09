package com.thenathe.vanillaplus.catchup.model;

import com.thenathe.vanillaplus.catchup.GrowthSteps;
import java.util.random.RandomGenerator;

/**
 * A melon or pumpkin stem. Until age 7 it ages like a crop. Fully grown, each successful random tick picks one of the
 * four sides at random and puts a fruit there if that side has room; vanilla's roll lands on a free side with chance
 * {@code freeSides / 4}, and then on each free side equally often.
 */
public final class StemGrowth implements GrowthSteps {
    public static final int MAX_AGE = 7;
    private static final int SIDES = 4;

    private final double chance;
    private final int freeSides;
    private final RandomGenerator random;
    private int age;
    private int fruitSide = -1;

    /**
     * @param chance    the chance per random tick that vanilla's growth roll succeeds
     * @param freeSides how many of the four sides could take a fruit
     */
    public StemGrowth(int age, double chance, int freeSides, RandomGenerator random) {
        this.age = age;
        this.chance = chance;
        this.freeSides = freeSides;
        this.random = random;
    }

    public int age() {
        return age;
    }

    /** Which free side got the fruit, counted among the free sides, or -1 if none did. */
    public int fruitSide() {
        return fruitSide;
    }

    @Override
    public double stepChance() {
        if (fruitSide >= 0) {
            return 0;
        }
        return age < MAX_AGE ? chance : chance * freeSides / SIDES;
    }

    @Override
    public boolean step() {
        if (age < MAX_AGE) {
            age++;
            return true;
        }
        fruitSide = random.nextInt(freeSides);
        return false;
    }
}
