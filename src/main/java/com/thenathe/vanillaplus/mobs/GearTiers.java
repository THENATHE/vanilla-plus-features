package com.thenathe.vanillaplus.mobs;

import java.util.function.DoubleSupplier;

/** How good a mob's armour and weapon are, as an index into vanilla's armour types. */
final class GearTiers {
    /** Vanilla's armour types in its own order (see {@code Mob.getEquipmentForSlot}), then netherite. */
    static final int LEATHER = 0;
    static final int NETHERITE = 6;
    /** Vanilla starts a mob's armour at one of the first three types. */
    static final int STARTING_TIERS = 3;
    /** Each step above the starting type is taken with this chance, multiplied by the scaling factor. */
    static final double STEP_CHANCE = 0.25;

    private GearTiers() {
    }

    /**
     * Vanilla's starting type, then one step up per successful roll, each with a chance that grows with the scaling
     * factor, never above the ceiling.
     */
    static int roll(DoubleSupplier random, int start, int ceiling, double factor) {
        int tier = Math.min(start, ceiling);
        double stepChance = Math.min(1, STEP_CHANCE * factor);
        for (int step = tier; step < ceiling; step++) {
            if (random.getAsDouble() < stepChance) {
                tier++;
            }
        }
        return Math.clamp(tier, LEATHER, NETHERITE);
    }
}
