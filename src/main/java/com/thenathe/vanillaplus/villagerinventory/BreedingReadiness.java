package com.thenathe.vanillaplus.villagerinventory;

/** What the info slot says about breeding, from the same numbers vanilla's breeding check uses. */
public enum BreedingReadiness {
    READY,
    READY_WHEN_AWAKE,
    RESTING,
    NEEDS_FOOD,
    TOO_YOUNG,
    NEVER;

    /** Vanilla's villagers breed once the food they ate and the food they carry add up to 12 points. */
    public static final int FOOD_NEEDED = 12;

    /**
     * @param age the villager's age as vanilla keeps it: below 0 for a baby, above 0 while it rests after
     *            breeding, 0 when it may breed
     */
    public static BreedingReadiness of(int foodPoints, int age, boolean sleeping) {
        if (age < 0) {
            return TOO_YOUNG;
        }
        if (foodPoints < FOOD_NEEDED) {
            return NEEDS_FOOD;
        }
        if (age > 0) {
            return RESTING;
        }
        return sleeping ? READY_WHEN_AWAKE : READY;
    }
}
