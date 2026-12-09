package com.thenathe.vanillaplus.recipegen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.thenathe.vanillaplus.recipegen.GainCheck.Recipe;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class GainCheckTest {
    private static Recipe recipe(String result, int count, String... inputs) {
        List<List<String>> slots = new ArrayList<>();
        for (String input : inputs) {
            slots.add(List.of(input.split("\\|")));
        }
        return new Recipe(result + "_from_" + String.join("_", inputs), slots, result, count);
    }

    /** Vanilla's oak: a log makes four planks, two planks four sticks, six planks four stairs or six slabs. */
    private static List<Recipe> oak() {
        List<Recipe> recipes = new ArrayList<>();
        recipes.add(recipe("planks", 4, "log"));
        recipes.add(recipe("stick", 4, "planks", "planks"));
        recipes.add(recipe("stairs", 4, "planks", "planks", "planks", "planks", "planks", "planks"));
        recipes.add(recipe("slab", 6, "planks", "planks", "planks"));
        recipes.add(recipe("fence", 3, "planks", "stick", "planks", "planks", "stick", "planks"));
        return recipes;
    }

    @Test
    void vanillaPricesSettle() {
        GainCheck.Outcome outcome = GainCheck.run(oak());
        assertTrue(outcome.safe());
        assertEquals(Fraction.of(1, 4), outcome.values().get("planks"));
        assertEquals(Fraction.of(1, 8), outcome.values().get("slab"));
    }

    @Test
    void fairCuttingAndRecyclingIsSafe() {
        List<Recipe> recipes = new ArrayList<>(oak());
        recipes.add(recipe("stairs", 4, "log"));
        recipes.add(recipe("slab", 8, "log"));
        recipes.add(recipe("planks", 1, "stairs"));
        recipes.add(recipe("planks", 1, "slab", "slab"));
        recipes.add(recipe("stick", 3, "fence"));
        assertTrue(GainCheck.run(recipes).safe());
    }

    @Test
    void aRoundTripThatGivesBackMoreIsCaught() {
        List<Recipe> recipes = new ArrayList<>(oak());
        // Cut a plank into two stairs, then each stair back into a plank.
        recipes.add(recipe("stairs", 2, "planks"));
        recipes.add(recipe("planks", 1, "stairs"));
        GainCheck.Outcome outcome = GainCheck.run(recipes);
        assertFalse(outcome.safe());
        assertTrue(outcome.gainable().contains("planks") || outcome.gainable().contains("stairs"));
    }

    @Test
    void aGainHiddenBehindAChoiceOfIngredientIsCaught() {
        List<Recipe> recipes = new ArrayList<>(oak());
        recipes.add(recipe("log", 1, "planks|stick", "planks|stick"));
        assertFalse(GainCheck.run(recipes).safe());
    }

    @Test
    void itemsMadeOnlyFromEachOtherStillGetChecked() {
        List<Recipe> recipes = List.of(recipe("a", 1, "b"), recipe("b", 2, "a"));
        assertFalse(GainCheck.run(recipes).safe());
        assertTrue(GainCheck.run(List.of(recipe("a", 1, "b"), recipe("b", 1, "a"))).safe());
    }

    @Test
    void fractionsStayExact() {
        assertEquals(Fraction.of(5, 3), Fraction.parse("5/3"));
        assertEquals(2, Fraction.of(4).wholeTimes(Fraction.of(5, 3)));
        assertEquals(Fraction.ONE, Fraction.of(1, 3).times(3));
    }
}
