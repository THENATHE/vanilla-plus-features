package com.thenathe.vanillaplus.catchup.model;

import com.thenathe.vanillaplus.catchup.GrowthSteps;

/**
 * A plant that gains one age at a time with the same chance on each random tick until it is fully grown: crops,
 * nether wart, cocoa, sweet berry bushes, and a stem before it bears fruit.
 */
public class StagedGrowth implements GrowthSteps {
    private final int maxAge;
    private final double chance;
    private int age;

    public StagedGrowth(int age, int maxAge, double chance) {
        this.age = age;
        this.maxAge = maxAge;
        this.chance = chance;
    }

    public int age() {
        return age;
    }

    @Override
    public double stepChance() {
        return age < maxAge ? chance : 0;
    }

    @Override
    public boolean step() {
        age++;
        return age < maxAge;
    }
}
