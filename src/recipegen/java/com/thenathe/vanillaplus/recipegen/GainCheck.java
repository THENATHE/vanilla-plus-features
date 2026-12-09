package com.thenathe.vanillaplus.recipegen;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Proves that a set of recipes can't be used to gain items, or finds the items that can be gained.
 *
 * <p>Every item gets a value: the least it costs to make, in raw materials, by any of the recipes. Items no recipe
 * makes start at 1. If such values exist with no recipe making its output worth more than its inputs, no chain of
 * crafting, cutting and smelting can ever end with more than it started with. A round trip that gains items shows up
 * as values that keep falling: each trip round the loop makes the looped item cheaper again. That is the failure
 * reported here, with the items whose values never settled.
 */
public final class GainCheck {
    /** How many times one item's value may fall before the check calls it a loop. Real recipe chains settle in a few. */
    public static final int MAX_FALLS_PER_ITEM = 256;

    /**
     * One recipe. Each slot lists the items that may fill it; the recipe makes {@code count} of {@code result}.
     */
    public record Recipe(String id, List<List<String>> slots, String result, int count) {
    }

    /** The values found, and the items that can be gained (empty when there are none). */
    public record Outcome(Map<String, Fraction> values, Set<String> gainable) {
        public boolean safe() {
            return gainable.isEmpty();
        }
    }

    private GainCheck() {
    }

    public static Outcome run(Collection<Recipe> recipes) {
        Set<String> made = new HashSet<>();
        Set<String> used = new HashSet<>();
        for (Recipe recipe : recipes) {
            made.add(recipe.result());
            recipe.slots().forEach(used::addAll);
        }
        Map<String, Fraction> values = new HashMap<>();
        for (String item : used) {
            if (!made.contains(item)) {
                values.put(item, Fraction.ONE);
            }
        }

        Map<String, Integer> falls = new HashMap<>();
        Set<String> gainable = new TreeSet<>();
        int maxPasses = made.size() + used.size() + 2;
        for (int pass = 0; pass < maxPasses; pass++) {
            boolean changed = false;
            for (Recipe recipe : recipes) {
                Fraction cost = cost(recipe, values);
                if (cost == null) {
                    continue;
                }
                Fraction each = cost.dividedBy(recipe.count());
                Fraction current = values.get(recipe.result());
                if (current == null || each.compareTo(current) < 0) {
                    values.put(recipe.result(), each);
                    changed = true;
                    if (current != null && falls.merge(recipe.result(), 1, Integer::sum) > MAX_FALLS_PER_ITEM) {
                        gainable.add(recipe.result());
                    }
                }
            }
            if (!gainable.isEmpty()) {
                return new Outcome(values, gainable);
            }
            if (!changed && !seedUnreached(used, values)) {
                return new Outcome(values, gainable);
            }
        }
        // Still changing after every chain had its chance to settle: whatever changed last is in a loop.
        for (Recipe recipe : recipes) {
            Fraction cost = cost(recipe, values);
            Fraction current = values.get(recipe.result());
            if (cost != null && current != null && cost.dividedBy(recipe.count()).compareTo(current) < 0) {
                gainable.add(recipe.result());
            }
        }
        return new Outcome(values, gainable);
    }

    /**
     * Items only made from each other, with no way in from raw materials, never get a value from the passes above.
     * They start at 1 too. Returns whether there were any.
     */
    private static boolean seedUnreached(Set<String> used, Map<String, Fraction> values) {
        List<String> unreached = new ArrayList<>();
        for (String item : used) {
            if (!values.containsKey(item)) {
                unreached.add(item);
            }
        }
        unreached.forEach(item -> values.put(item, Fraction.ONE));
        return !unreached.isEmpty();
    }

    /** The cheapest way to fill every slot, or null while some slot has nothing with a value yet. */
    private static Fraction cost(Recipe recipe, Map<String, Fraction> values) {
        Fraction total = Fraction.ZERO;
        for (List<String> slot : recipe.slots()) {
            Fraction cheapest = null;
            for (String item : slot) {
                Fraction value = values.get(item);
                if (value != null && (cheapest == null || value.compareTo(cheapest) < 0)) {
                    cheapest = value;
                }
            }
            if (cheapest == null) {
                return null;
            }
            total = total.plus(cheapest);
        }
        return total;
    }
}
