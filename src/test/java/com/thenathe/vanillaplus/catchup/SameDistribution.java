package com.thenathe.vanillaplus.catchup;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.TreeMap;
import java.util.function.IntSupplier;

/**
 * Compares two ways of producing an outcome by a two-sample chi-square test. The seeds are fixed, so a test either
 * always passes or always fails; the threshold is the 0.1% point, so a correct model fails only by a very bad seed.
 */
public final class SameDistribution {
    /** Bins with fewer outcomes than this between both samples are pooled, as the test needs. */
    private static final int SMALLEST_BIN = 10;
    /** The normal quantile for a 0.1% false alarm rate. */
    private static final double Z_AT_ONE_IN_A_THOUSAND = 3.09;

    private SameDistribution() {
    }

    public static void assertSame(int trials, IntSupplier model, IntSupplier bruteForce) {
        Map<Integer, int[]> counts = new TreeMap<>();
        for (int i = 0; i < trials; i++) {
            counts.computeIfAbsent(model.getAsInt(), key -> new int[2])[0]++;
            counts.computeIfAbsent(bruteForce.getAsInt(), key -> new int[2])[1]++;
        }
        double statistic = 0;
        int bins = 0;
        int pooledModel = 0;
        int pooledBrute = 0;
        for (int[] pair : counts.values()) {
            if (pair[0] + pair[1] < SMALLEST_BIN) {
                pooledModel += pair[0];
                pooledBrute += pair[1];
                continue;
            }
            statistic += square(pair[0] - pair[1]) / (pair[0] + pair[1]);
            bins++;
        }
        if (pooledModel + pooledBrute > 0) {
            statistic += square(pooledModel - pooledBrute) / (pooledModel + pooledBrute);
            bins++;
        }
        if (bins <= 1) {
            assertEquals(1, counts.size(), "a single outcome on both sides: " + describe(counts));
            return;
        }
        double critical = criticalValue(bins - 1);
        assertTrue(statistic < critical, "chi-square " + statistic + " over " + critical + " for " + describe(counts));
    }

    /** Wilson and Hilferty's approximation to the chi-square quantile. */
    private static double criticalValue(int degrees) {
        double a = 2.0 / (9.0 * degrees);
        return degrees * Math.pow(1 - a + Z_AT_ONE_IN_A_THOUSAND * Math.sqrt(a), 3);
    }

    private static double square(double value) {
        return value * value;
    }

    private static String describe(Map<Integer, int[]> counts) {
        StringBuilder text = new StringBuilder();
        counts.forEach((outcome, pair) -> text.append(outcome).append('=').append(pair[0]).append('/').append(pair[1]).append(' '));
        return text.toString().trim();
    }
}
