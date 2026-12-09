package com.thenathe.vanillaplus.catchup;

/**
 * A plant that grows one step at a time on random ticks: a crop gaining an age, a cane column gaining a block. It
 * keeps its own state, so {@link RandomTicks#run} can ask for the chance of the next step after each one.
 */
public interface GrowthSteps {
    /**
     * The chance that one random tick on the plant's growing block makes its next step, as vanilla rolls it there
     * now. 0 when no further step can happen in the conditions the plant has.
     */
    double stepChance();

    /** Takes the next step. Returns false when the plant can't grow any further. */
    boolean step();
}
