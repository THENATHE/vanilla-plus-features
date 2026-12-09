package com.thenathe.vanillaplus.recipegen;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Stream;

/**
 * Writes the data for "More stonecutter recipes" from the game's own recipes and {@code src/recipegen/rules.json}.
 * The build runs it; a new game version is picked up by building against it and reading the report.
 *
 * <ul>
 * <li><b>Wood.</b> Each wood is found from its planks recipe (a log tag gives so many planks). Everything crafted only
 * from that wood's planks, logs and sticks is priced in planks by its cheapest crafting recipe, with the rules'
 * price overrides (stairs one for one, two slabs a plank). The stonecutter then cuts planks and logs into as many as
 * that price allows, rounded down, and logs into their wood blocks one for one.</li>
 * <li><b>Copper.</b> The products listed in the rules are priced in ingots and cut from each copper block of the same
 * weathering and wax.</li>
 * <li><b>Stone.</b> Routes vanilla's stonecutter makes from some other base, or the rules' crafted shapes (buttons),
 * that one of its bases still can't cut, at the price of the cheapest chain of cuts.</li>
 * <li><b>Recycling.</b> Wood products cut back into planks, or sticks where planks would give too much; stone
 * products back into the block their family starts from. Always rounded down.</li>
 * <li><b>Slabs.</b> A crafting recipe puts two slabs side by side back into the block they were cut from.</li>
 * </ul>
 *
 * <p>Nothing vanilla already has is written again. Last, every recipe of the game and ours goes through
 * {@link GainCheck}; a way to gain items that vanilla alone doesn't have stops the build.
 */
public final class StonecutterRecipes {
    private static final String NAMESPACE = "vanilla_plus_features";
    private static final String MASTER_SETTING = "stonecutterRecipes";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private record Group(String folder, String setting) {
    }

    private static final Group WOOD = new Group("stonecutter/wood", "stonecutterWood");
    private static final Group WOOD_RECYCLING = new Group("stonecutter/wood_recycling", "stonecutterWoodRecycling");
    private static final Group COPPER = new Group("stonecutter/copper", "stonecutterCopper");
    private static final Group STONE = new Group("stonecutter/stone", "stonecutterStone");
    private static final Group STONE_RECYCLING = new Group("stonecutter/stone_recycling", "stonecutterStoneRecycling");
    private static final Group SLABS = new Group("slab_reassembly", "slabReassembly");

    /** A recipe to write. {@code input} is an item id or a {@code #tag}. */
    private record Planned(Group group, String path, String input, List<String> inputItems, String result, int count,
                           boolean slabCrafting) {
        GainCheck.Recipe forCheck() {
            List<List<String>> slots = slabCrafting ? List.of(inputItems, inputItems) : List.of(inputItems);
            return new GainCheck.Recipe(NAMESPACE + ":" + path, slots, result, count);
        }
    }

    private record WoodFamily(String planks, String logTag, List<String> logs, Fraction logValue) {
    }

    private record Edge(String from, String to, Fraction cost) {
    }

    private final RecipeBook book;
    private final JsonObject rules;
    private final int maxCount;
    private final Set<String> vanillaRoutes = new HashSet<>();
    /** "input>result" for every furnace, smoker and campfire recipe. */
    private final Set<String> cookingRoutes = new HashSet<>();
    private final Set<String> smelted = new HashSet<>();
    private final Map<String, Planned> planned = new TreeMap<>();
    private final List<String> alreadyInVanilla = new ArrayList<>();
    private final List<String> notes = new ArrayList<>();

    StonecutterRecipes(RecipeBook book, JsonObject rules) {
        this.book = book;
        this.rules = rules;
        this.maxCount = rules.get("max_count").getAsInt();
        for (RecipeBook.Entry entry : book.recipes(RecipeBook.Kind.STONECUTTING)) {
            for (String input : entry.slots().getFirst()) {
                vanillaRoutes.add(route(input, entry.result()));
            }
        }
        for (RecipeBook.Entry entry : book.recipes(RecipeBook.Kind.COOKING)) {
            smelted.add(entry.result());
            for (String input : entry.slots().getFirst()) {
                cookingRoutes.add(route(input, entry.result()));
            }
        }
    }

    /** Arguments: the rules file, the folder to write the data into, and the report file. */
    public static void main(String[] args) throws IOException {
        if (args.length != 3) {
            throw new IllegalArgumentException("Usage: StonecutterRecipes <rules.json> <output folder> <report file>");
        }
        JsonObject rules = JsonParser.parseString(Files.readString(Path.of(args[0]))).getAsJsonObject();
        StonecutterRecipes generator = new StonecutterRecipes(RecipeBook.fromClasspath(), rules);
        generator.plan();
        List<String> report = new ArrayList<>(generator.report());

        GainCheck.Outcome vanillaOnly = GainCheck.run(generator.vanillaRecipes());
        GainCheck.Outcome combined = GainCheck.run(generator.allRecipes());
        Set<String> gainedThroughOurs = new TreeSet<>(combined.gainable());
        gainedThroughOurs.removeAll(vanillaOnly.gainable());
        if (!vanillaOnly.safe()) {
            report.add("");
            report.add("Warning: vanilla's own recipes can gain these items: " + vanillaOnly.gainable());
        }
        report.add("");
        report.add(gainedThroughOurs.isEmpty() ? "Round-trip check: no recipe of ours lets anything be gained."
                : "Round-trip check FAILED: these items can be gained through our recipes: " + gainedThroughOurs);
        List<String> bypasses = generator.furnaceBypasses();
        report.add(bypasses.isEmpty() ? "Furnace check: no recipe of ours skips smelting."
                : "Furnace check FAILED: these recipes skip smelting: " + bypasses);

        Path reportFile = Path.of(args[2]);
        Files.createDirectories(reportFile.getParent());
        Files.write(reportFile, report, StandardCharsets.UTF_8);
        System.out.println(String.join(System.lineSeparator(), report.subList(0, Math.min(report.size(), 12))));
        System.out.println("Full report: " + reportFile);
        if (!gainedThroughOurs.isEmpty()) {
            throw new IllegalStateException("Stonecutter recipes would let players gain items: " + gainedThroughOurs);
        }
        if (!bypasses.isEmpty()) {
            throw new IllegalStateException("Stonecutter recipes would skip the furnace: " + bypasses);
        }
        generator.write(Path.of(args[1]));
    }

    void plan() {
        planWood();
        planCopper();
        planStone();
        planSlabs();
    }

    List<GainCheck.Recipe> vanillaRecipes() {
        return book.recipes().stream().map(RecipeBook.Entry::forCheck).toList();
    }

    List<GainCheck.Recipe> allRecipes() {
        List<GainCheck.Recipe> all = new ArrayList<>(vanillaRecipes());
        planned.values().forEach(recipe -> all.add(recipe.forCheck()));
        return all;
    }

    Map<String, Integer> plannedCounts() {
        Map<String, Integer> counts = new TreeMap<>();
        planned.values().forEach(recipe -> counts.merge(recipe.group().folder(), 1, Integer::sum));
        return counts;
    }

    // ---- wood ---------------------------------------------------------------------------------------------------

    private void planWood() {
        JsonObject wood = rules.getAsJsonObject("wood");
        String stick = wood.get("stick").getAsString();
        for (RecipeBook.Entry entry : book.recipes(RecipeBook.Kind.CRAFTING)) {
            if (entry.result().endsWith("_planks") && entry.type().equals("minecraft:crafting_shapeless")
                    && entry.slots().size() == 1 && entry.rawSlots().getFirst().startsWith("#")) {
                planWoodFamily(new WoodFamily(entry.result(), entry.rawSlots().getFirst(), entry.slots().getFirst(),
                        Fraction.of(entry.count())), wood, stick);
            }
        }
    }

    private void planWoodFamily(WoodFamily family, JsonObject wood, String stick) {
        Fraction stickValue = Fraction.parse(wood.get("stick_value").getAsString());
        Set<String> deny = strings(wood.getAsJsonArray("deny"));
        Map<String, Fraction> values = new HashMap<>();
        values.put(family.planks(), Fraction.ONE);
        values.put(stick, stickValue);
        family.logs().forEach(log -> values.put(log, family.logValue()));
        Set<String> materials = Set.copyOf(values.keySet());

        Map<String, Fraction> products = new TreeMap<>();
        for (int pass = 0; ; pass++) {
            if (pass > 64) {
                throw new IllegalStateException("Prices for " + family.planks() + " never settle");
            }
            boolean changed = false;
            for (RecipeBook.Entry recipe : book.recipes(RecipeBook.Kind.CRAFTING)) {
                if (materials.contains(recipe.result()) || deny.contains(recipe.result())) {
                    continue;
                }
                Fraction cost = familyCost(recipe, values, stick);
                if (cost == null) {
                    continue;
                }
                Fraction each = cost.dividedBy(recipe.count());
                Fraction current = products.get(recipe.result());
                if (current == null || each.compareTo(current) < 0) {
                    products.put(recipe.result(), each);
                    values.put(recipe.result(), each);
                    changed = true;
                }
            }
            if (!changed) {
                break;
            }
        }

        // Logs into planks as in crafting, and into their wood blocks (stripped into stripped) one for one.
        stonecut(WOOD, family.logTag(), family.logs(), family.planks(), family.logValue().floor());
        for (RecipeBook.Entry recipe : book.recipes(RecipeBook.Kind.CRAFTING)) {
            String input = recipe.singleItem();
            if (family.logs().contains(recipe.result()) && input != null && family.logs().contains(input)
                    && !input.equals(recipe.result())) {
                stonecut(WOOD, input, List.of(input), recipe.result(), 1);
            }
        }

        Map<String, Fraction> overrides = fractions(wood.getAsJsonObject("price_overrides"));
        List<String> toSticks = strings(wood.getAsJsonArray("recycle_to_sticks")).stream().toList();
        for (Map.Entry<String, Fraction> product : products.entrySet()) {
            String item = product.getKey();
            Fraction price = price(item, product.getValue(), overrides);
            stonecut(WOOD, family.planks(), List.of(family.planks()), item, Fraction.ONE.wholeTimes(price));
            stonecut(WOOD, family.logTag(), family.logs(), item, family.logValue().wholeTimes(price));

            boolean sticksOnly = toSticks.stream().anyMatch(item::endsWith);
            long planksBack = sticksOnly ? 0 : price.floor();
            if (planksBack >= 1) {
                stonecut(WOOD_RECYCLING, item, List.of(item), family.planks(), planksBack);
            } else {
                stonecut(WOOD_RECYCLING, item, List.of(item), stick, price.wholeTimes(stickValue));
            }
        }

        String woodName = family.planks().substring(0, family.planks().length() - "_planks".length()) + "_";
        for (RecipeBook.Entry recipe : book.recipes(RecipeBook.Kind.CRAFTING)) {
            String item = recipe.result();
            if (item.startsWith(woodName) && !materials.contains(item) && !products.containsKey(item)
                    && !hasRoute(family.planks(), item) && family.logs().stream().noneMatch(log -> hasRoute(log, item))) {
                notes.add("No stonecutter route: " + item + " (needs something other than this wood, or is denied)");
            }
        }
        for (Map.Entry<String, Fraction> product : products.entrySet()) {
            if (family.logValue().wholeTimes(price(product.getKey(), product.getValue(), overrides)) == 0) {
                notes.add("No stonecutter route: " + product.getKey() + " (costs " + product.getValue()
                        + " planks, more than a log gives)");
            }
        }
    }

    /**
     * What a recipe costs in planks when every slot takes only this wood's materials or sticks, and at least one slot
     * takes the wood itself; null otherwise.
     */
    private static Fraction familyCost(RecipeBook.Entry recipe, Map<String, Fraction> values, String stick) {
        Fraction total = Fraction.ZERO;
        boolean usesWood = false;
        for (List<String> slot : recipe.slots()) {
            Fraction cheapest = null;
            for (String item : slot) {
                Fraction value = values.get(item);
                if (value == null) {
                    return null;
                }
                if (cheapest == null || value.compareTo(cheapest) < 0) {
                    cheapest = value;
                }
            }
            if (cheapest == null) {
                return null;
            }
            usesWood |= !slot.contains(stick);
            total = total.plus(cheapest);
        }
        return usesWood ? total : null;
    }

    private static Fraction price(String item, Fraction crafted, Map<String, Fraction> overrides) {
        for (Map.Entry<String, Fraction> override : overrides.entrySet()) {
            if (item.endsWith(override.getKey()) && override.getValue().compareTo(crafted) < 0) {
                return override.getValue();
            }
        }
        return crafted;
    }

    // ---- copper -------------------------------------------------------------------------------------------------

    private void planCopper() {
        JsonObject copper = rules.getAsJsonObject("copper");
        Map<String, Fraction> units = fractions(copper.getAsJsonObject("unit_values"));
        Fraction blockValue = Fraction.parse(copper.get("block_value").getAsString());
        for (JsonElement element : copper.getAsJsonArray("products")) {
            String product = element.getAsString();
            Fraction price = null;
            for (RecipeBook.Entry recipe : book.recipes(RecipeBook.Kind.CRAFTING)) {
                if (!recipe.result().equals(product)) {
                    continue;
                }
                Fraction cost = familyCost(recipe, units, "");
                if (cost != null) {
                    Fraction each = cost.dividedBy(recipe.count());
                    price = price == null || each.compareTo(price) < 0 ? each : price;
                }
            }
            if (price == null) {
                notes.add("Copper product with no ingot recipe: " + product);
                continue;
            }
            for (Map.Entry<String, JsonElement> variant : copper.getAsJsonObject("variants").entrySet()) {
                String block = variant.getKey();
                String item = "minecraft:" + variant.getValue().getAsString() + path(product);
                if (!book.knows(block) || !book.knows(item)) {
                    notes.add("Copper variant not in this version: " + (book.knows(block) ? item : block));
                    continue;
                }
                stonecut(COPPER, block, List.of(block), item, blockValue.wholeTimes(price));
            }
        }
    }

    // ---- stone --------------------------------------------------------------------------------------------------

    private void planStone() {
        JsonObject stone = rules.getAsJsonObject("stone");
        Set<String> deny = strings(stone.getAsJsonArray("deny"));
        List<String> craftedShapes = strings(stone.getAsJsonArray("crafted_shapes")).stream().toList();

        Set<String> bases = new TreeSet<>();
        Set<String> cutProducts = new HashSet<>();
        List<Edge> edges = new ArrayList<>();
        for (RecipeBook.Entry entry : book.recipes(RecipeBook.Kind.STONECUTTING)) {
            cutProducts.add(entry.result());
            for (String input : entry.slots().getFirst()) {
                bases.add(input);
                edges.add(new Edge(input, entry.result(), Fraction.of(1, entry.count())));
            }
        }
        for (RecipeBook.Entry entry : book.recipes(RecipeBook.Kind.CRAFTING)) {
            String input = entry.singleItem();
            boolean shape = craftedShapes.stream().anyMatch(entry.result()::endsWith);
            if (input != null && bases.contains(input) && (cutProducts.contains(entry.result()) || shape)) {
                edges.add(new Edge(input, entry.result(), Fraction.of(entry.slots().size(), entry.count())));
            }
        }

        Map<String, Map<String, Fraction>> reach = new TreeMap<>();
        for (String base : bases) {
            reach.put(base, cheapestFrom(base, edges));
        }
        for (Map.Entry<String, Map<String, Fraction>> from : reach.entrySet()) {
            for (Map.Entry<String, Fraction> to : from.getValue().entrySet()) {
                if (!deny.contains(to.getKey()) && !hasRoute(from.getKey(), to.getKey())) {
                    stonecut(STONE, from.getKey(), List.of(from.getKey()), to.getKey(), Fraction.ONE.wholeTimes(to.getValue()));
                }
            }
        }

        // Each product goes back to the block its family starts from: one nothing else cuts or crafts into. Cuts that
        // undo a furnace (stone into cobblestone) don't count, so cobblestone stays a family of its own and nothing
        // recycles into stone without smelting. Where a product has several, a block that isn't smelted wins (cobbled
        // deepslate over deepslate).
        List<Edge> upstream = edges.stream().filter(edge -> !cooksInto(edge.to(), edge.from())).toList();
        Map<String, Map<String, Fraction>> recycleReach = new TreeMap<>();
        for (String base : bases) {
            recycleReach.put(base, cheapestFrom(base, upstream));
        }
        Set<String> produced = new TreeSet<>();
        upstream.forEach(edge -> produced.add(edge.to()));
        List<String> roots = bases.stream().filter(base -> !produced.contains(base))
                .sorted(Comparator.comparing((String base) -> smelted.contains(base)).thenComparing(base -> base))
                .toList();
        for (String product : produced) {
            String root = roots.stream().filter(base -> recycleReach.get(base).containsKey(product)).findFirst().orElse(null);
            if (root == null) {
                notes.add("Stone product with no base to go back to: " + product);
                continue;
            }
            stonecut(STONE_RECYCLING, product, List.of(product), root, recycleReach.get(root).get(product).floor());
        }
    }

    /** The cheapest chain of cuts and crafts from {@code base} to everything it reaches, in units of {@code base}. */
    private static Map<String, Fraction> cheapestFrom(String base, List<Edge> edges) {
        Map<String, Fraction> cost = new TreeMap<>();
        cost.put(base, Fraction.ONE);
        for (int pass = 0; pass <= edges.size(); pass++) {
            boolean changed = false;
            for (Edge edge : edges) {
                Fraction from = cost.get(edge.from());
                if (from == null) {
                    continue;
                }
                Fraction through = from.times(edge.cost());
                Fraction current = cost.get(edge.to());
                if (current == null || through.compareTo(current) < 0) {
                    cost.put(edge.to(), through);
                    changed = true;
                }
            }
            if (!changed) {
                break;
            }
        }
        cost.remove(base);
        return cost;
    }

    // ---- slabs --------------------------------------------------------------------------------------------------

    private void planSlabs() {
        for (RecipeBook.Entry entry : book.recipes(RecipeBook.Kind.CRAFTING)) {
            String slab = entry.result();
            if (!slab.endsWith("_slab") || !entry.pattern().equals(List.of("###")) || entry.rawSlots().getFirst().startsWith("#")) {
                continue;
            }
            String block = slabBlock(slab, entry.slots().getFirst());
            if (clashesWithVanilla(slab)) {
                notes.add("Slab reassembly left out, vanilla already uses two " + slab + " in a recipe");
                continue;
            }
            planned.put(SLABS.folder() + "/" + path(block) + "_from_" + path(slab),
                    new Planned(SLABS, SLABS.folder() + "/" + path(block) + "_from_" + path(slab), slab, List.of(slab), block, 1, true));
        }
    }

    /** The block a slab came from: the one named like it where the recipe takes a choice (quartz, purpur). */
    private static String slabBlock(String slab, List<String> choices) {
        String stem = slab.substring(0, slab.length() - "_slab".length());
        for (String candidate : List.of(stem, stem + "_block", stem + "s", stem + "_planks")) {
            if (choices.contains(candidate)) {
                return candidate;
            }
        }
        return choices.getFirst();
    }

    private boolean clashesWithVanilla(String slab) {
        for (RecipeBook.Entry entry : book.recipes(RecipeBook.Kind.CRAFTING)) {
            boolean sideBySide = entry.pattern().size() == 1 || entry.type().equals("minecraft:crafting_shapeless");
            if (sideBySide && entry.slots().size() == 2 && entry.slots().stream().allMatch(slot -> slot.contains(slab))) {
                return true;
            }
        }
        return false;
    }

    // ---- shared -------------------------------------------------------------------------------------------------

    private void stonecut(Group group, String input, List<String> inputItems, String result, long count) {
        if (count < 1 || inputItems.contains(result)) {
            return;
        }
        if (inputItems.stream().anyMatch(item -> hasRoute(item, result))) {
            alreadyInVanilla.add(input + " -> " + result);
            return;
        }
        if (count > maxCount) {
            notes.add("Capped at " + maxCount + ": " + input + " -> " + count + " " + result);
            count = maxCount;
        }
        String inputName = path(input.startsWith("#") ? input.substring(1) : input);
        String recipePath = group.folder() + "/" + path(result) + "_from_" + inputName;
        planned.put(recipePath, new Planned(group, recipePath, input, inputItems, result, (int) count, false));
    }

    private boolean cooksInto(String input, String result) {
        return cookingRoutes.contains(route(input, result));
    }

    /** Recipes of ours that would turn something into what it smelts into, skipping the furnace. */
    List<String> furnaceBypasses() {
        List<String> bypasses = new ArrayList<>();
        for (Planned recipe : planned.values()) {
            if (recipe.inputItems().stream().anyMatch(item -> cooksInto(item, recipe.result()))) {
                bypasses.add(recipe.input() + " -> " + recipe.result());
            }
        }
        return bypasses;
    }

    private boolean hasRoute(String input, String result) {
        return vanillaRoutes.contains(route(input, result));
    }

    private static String route(String input, String result) {
        return input + ">" + result;
    }

    List<String> report() {
        List<String> lines = new ArrayList<>();
        lines.add("More stonecutter recipes: " + planned.size() + " recipes written");
        plannedCounts().forEach((folder, count) -> lines.add("  " + folder + ": " + count));
        lines.add("");
        lines.add("Routes vanilla already has, so not written (" + alreadyInVanilla.size() + "):");
        alreadyInVanilla.stream().sorted().forEach(route -> lines.add("  " + route));
        lines.add("");
        lines.add("Missing routes and other notes (" + notes.size() + "):");
        notes.stream().sorted().distinct().forEach(note -> lines.add("  " + note));
        lines.add("");
        lines.add("Every recipe written:");
        planned.values().forEach(recipe -> lines.add("  " + recipe.input() + " -> " + recipe.count() + " " + recipe.result()));
        return lines;
    }

    void write(Path output) throws IOException {
        Path data = output.resolve("data").resolve(NAMESPACE);
        if (Files.exists(output)) {
            try (Stream<Path> old = Files.walk(output)) {
                for (Path file : old.sorted(Comparator.reverseOrder()).toList()) {
                    Files.delete(file);
                }
            }
        }
        for (Planned recipe : planned.values()) {
            Path file = data.resolve("recipe").resolve(recipe.path() + ".json");
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(recipeJson(recipe)) + "\n", StandardCharsets.UTF_8);
            if (recipe.slabCrafting()) {
                Path advancement = data.resolve("advancement/recipes/building").resolve(recipe.path() + ".json");
                Files.createDirectories(advancement.getParent());
                Files.writeString(advancement, GSON.toJson(advancementJson(recipe)) + "\n", StandardCharsets.UTF_8);
            }
        }
    }

    private static JsonObject recipeJson(Planned recipe) {
        JsonObject json = new JsonObject();
        json.add("fabric:load_conditions", conditions(recipe.group()));
        JsonObject result = new JsonObject();
        result.addProperty("count", recipe.count());
        result.addProperty("id", recipe.result());
        if (recipe.slabCrafting()) {
            json.addProperty("type", "minecraft:crafting_shaped");
            json.addProperty("category", "building");
            json.addProperty("group", NAMESPACE + ":slab_reassembly");
            JsonObject key = new JsonObject();
            key.addProperty("#", recipe.input());
            json.add("key", key);
            JsonArray pattern = new JsonArray();
            pattern.add("##");
            json.add("pattern", pattern);
        } else {
            json.addProperty("type", "minecraft:stonecutting");
            json.addProperty("ingredient", recipe.input());
        }
        json.add("result", result);
        return json;
    }

    /** The slab recipes show in the recipe book once the player holds the slab, as vanilla's recipes do. */
    private static JsonObject advancementJson(Planned recipe) {
        String recipeId = NAMESPACE + ":" + recipe.path();
        Map<String, JsonObject> criteria = new LinkedHashMap<>();
        JsonObject hasSlab = new JsonObject();
        hasSlab.addProperty("trigger", "minecraft:inventory_changed");
        JsonObject slabConditions = new JsonObject();
        JsonArray items = new JsonArray();
        JsonObject predicate = new JsonObject();
        predicate.addProperty("items", recipe.input());
        items.add(predicate);
        slabConditions.add("items", items);
        hasSlab.add("conditions", slabConditions);
        criteria.put("has_slab", hasSlab);
        JsonObject hasRecipe = new JsonObject();
        hasRecipe.addProperty("trigger", "minecraft:recipe_unlocked");
        JsonObject recipeConditions = new JsonObject();
        recipeConditions.addProperty("recipes", recipeId);
        hasRecipe.add("conditions", recipeConditions);
        criteria.put("has_the_recipe", hasRecipe);

        JsonObject json = new JsonObject();
        json.add("fabric:load_conditions", conditions(recipe.group()));
        json.addProperty("parent", "minecraft:recipes/root");
        JsonObject criteriaJson = new JsonObject();
        criteria.forEach(criteriaJson::add);
        json.add("criteria", criteriaJson);
        JsonArray requirements = new JsonArray();
        JsonArray either = new JsonArray();
        either.add("has_slab");
        either.add("has_the_recipe");
        requirements.add(either);
        json.add("requirements", requirements);
        JsonObject rewards = new JsonObject();
        JsonArray recipes = new JsonArray();
        recipes.add(recipeId);
        rewards.add("recipes", recipes);
        json.add("rewards", rewards);
        return json;
    }

    private static JsonArray conditions(Group group) {
        JsonObject condition = new JsonObject();
        condition.addProperty("condition", NAMESPACE + ":settings");
        JsonArray settings = new JsonArray();
        settings.add(MASTER_SETTING);
        settings.add(group.setting());
        condition.add("settings", settings);
        JsonArray conditions = new JsonArray();
        conditions.add(condition);
        return conditions;
    }

    private static String path(String id) {
        return id.substring(id.indexOf(':') + 1);
    }

    private static Set<String> strings(JsonArray array) {
        Set<String> values = new TreeSet<>();
        array.forEach(element -> values.add(element.getAsString()));
        return values;
    }

    private static Map<String, Fraction> fractions(JsonObject object) {
        Map<String, Fraction> values = new LinkedHashMap<>();
        object.entrySet().forEach(entry -> values.put(entry.getKey(), Fraction.parse(entry.getValue().getAsString())));
        return values;
    }
}
