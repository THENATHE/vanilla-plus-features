package com.thenathe.vanillaplus.catchup.model;

/**
 * How an animal's age moves with time, as vanilla ticks it: a baby's (negative) age rises by one a tick until it is
 * 0, unless a golden dandelion has locked it, and a grown animal's breeding cooldown (positive) falls by one a tick
 * to 0.
 */
public final class Ageing {
    private Ageing() {
    }

    public static int after(int age, boolean ageLocked, long ticks) {
        if (age < 0 && !ageLocked) {
            return (int) Math.min(0, age + ticks);
        }
        if (age > 0) {
            return (int) Math.max(0, age - ticks);
        }
        return age;
    }
}
