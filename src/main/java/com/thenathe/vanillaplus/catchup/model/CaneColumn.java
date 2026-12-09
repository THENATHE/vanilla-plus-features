package com.thenathe.vanillaplus.catchup.model;

import com.thenathe.vanillaplus.catchup.GrowthSteps;

/**
 * A sugar cane column, as vanilla grows it: only the top block acts, and only with air above it while the column is
 * shorter than three. Every random tick there raises its age; a random tick at age 15 puts a new block on top
 * instead, and the old top goes back to age 0. The new block starts at 0 and carries on.
 */
public final class CaneColumn implements GrowthSteps {
    public static final int MAX_HEIGHT = 3;
    public static final int MAX_AGE = 15;

    private int age;
    private int height;
    private int emptyAbove;
    private int grown;

    /**
     * @param age        the top block's age
     * @param height     the column's height, the top block included
     * @param emptyAbove how many air blocks there are straight above the top, one after another
     */
    public CaneColumn(int age, int height, int emptyAbove) {
        this.age = age;
        this.height = height;
        this.emptyAbove = emptyAbove;
    }

    public int age() {
        return age;
    }

    /** Blocks added on top. */
    public int grown() {
        return grown;
    }

    @Override
    public double stepChance() {
        return emptyAbove > 0 && height < MAX_HEIGHT ? 1 : 0;
    }

    @Override
    public boolean step() {
        if (age < MAX_AGE) {
            age++;
            return true;
        }
        grown++;
        height++;
        emptyAbove--;
        age = 0;
        return stepChance() > 0;
    }
}
