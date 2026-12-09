package com.thenathe.vanillaplus.catchup.model;

import com.thenathe.vanillaplus.catchup.GrowthSteps;
import java.util.random.RandomGenerator;

/**
 * A cactus column, as vanilla grows it. Only the top block acts, and only with air above it. Each random tick there
 * raises its age by one up to 15. The tick at age 8 may put a flower on top (a 1 in 10 chance, 1 in 4 on a column
 * three or more high) if a cactus could stand there; a flower on top stops the column for good. The tick at age 15
 * puts a new cactus on top of a column shorter than three, and the old top goes back to age 0.
 *
 * <p>One difference, on purpose: vanilla grows a new block even where it can't stand (beside a solid block) and lets
 * it break off as an item a tick later, which is how cactus farms work. Catch-up doesn't run farms, so a column
 * stops at age 15 where its next block couldn't stand, and no item is made out of thin air.
 */
public final class CactusColumn implements GrowthSteps {
    public static final int MAX_HEIGHT = 3;
    public static final int MAX_AGE = 15;
    public static final int FLOWER_AGE = 8;
    public static final double FLOWER_CHANCE = 0.1;
    public static final double TALL_FLOWER_CHANCE = 0.25;

    private final boolean[] empty;
    private final boolean[] standable;
    private final RandomGenerator random;
    private int age;
    private int height;
    private int grown;
    private boolean flowered;

    /**
     * @param age       the top block's age
     * @param height    the column's height, the top block included
     * @param empty     for the blocks straight above the top, nearest first: whether each is air
     * @param standable for the same blocks: whether a cactus could stand there, with cactus below it
     */
    public CactusColumn(int age, int height, boolean[] empty, boolean[] standable, RandomGenerator random) {
        this.age = age;
        this.height = height;
        this.empty = empty;
        this.standable = standable;
        this.random = random;
    }

    public int age() {
        return age;
    }

    /** Blocks added on top. */
    public int grown() {
        return grown;
    }

    /** Whether a flower now sits on top of the column. */
    public boolean flowered() {
        return flowered;
    }

    @Override
    public double stepChance() {
        if (flowered || !isEmpty(grown)) {
            return 0;
        }
        if (age == MAX_AGE && (height >= MAX_HEIGHT || !isStandable(grown))) {
            return 0;
        }
        return 1;
    }

    @Override
    public boolean step() {
        if (age == FLOWER_AGE && isStandable(grown)) {
            double chance = height >= MAX_HEIGHT ? TALL_FLOWER_CHANCE : FLOWER_CHANCE;
            if (random.nextDouble() <= chance) {
                flowered = true;
            }
        } else if (age == MAX_AGE) {
            grown++;
            height++;
            age = 0;
            return stepChance() > 0;
        }
        age++;
        return stepChance() > 0;
    }

    private boolean isEmpty(int above) {
        return above < empty.length && empty[above];
    }

    private boolean isStandable(int above) {
        return above < standable.length && standable[above];
    }
}
