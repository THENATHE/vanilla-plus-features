package com.thenathe.vanillaplus.recipegen;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.net.JarURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

/** The game's own recipes and item tags, read from the Minecraft jar on the classpath. */
public final class RecipeBook {
    private static final String RECIPES = "data/minecraft/recipe/";
    private static final String ITEM_TAGS = "data/minecraft/tags/item/";

    public enum Kind { CRAFTING, STONECUTTING, COOKING, SMITHING }

    /**
     * One vanilla recipe, reduced to what pricing needs.
     *
     * @param slots for each ingredient slot, the items that may fill it
     * @param rawSlots each slot as written in the file: an item id, a {@code #tag}, or several ids joined by commas
     * @param pattern the rows of a shaped recipe, otherwise empty
     */
    public record Entry(String id, String type, Kind kind, List<List<String>> slots, List<String> rawSlots,
                        List<String> pattern, String result, int count) {
        public GainCheck.Recipe forCheck() {
            return new GainCheck.Recipe(id, slots, result, count);
        }

        /** The one item every slot asks for, or null when the slots differ or allow a choice. */
        public String singleItem() {
            String item = null;
            for (List<String> slot : slots) {
                if (slot.size() != 1 || item != null && !item.equals(slot.getFirst())) {
                    return null;
                }
                item = slot.getFirst();
            }
            return item;
        }
    }

    private final Map<String, Entry> recipes = new TreeMap<>();
    private final Map<String, JsonObject> rawTags = new TreeMap<>();
    private final Map<String, List<String>> resolvedTags = new TreeMap<>();
    private final Set<String> knownItems = new HashSet<>();

    private RecipeBook() {
    }

    /** Reads every recipe and item tag in the {@code minecraft} namespace of the jar that holds the game's data. */
    public static RecipeBook fromClasspath() throws IOException {
        URL marker = RecipeBook.class.getClassLoader().getResource(RECIPES + "stick.json");
        if (marker == null || !"jar".equals(marker.getProtocol())) {
            throw new IOException("The Minecraft jar with the game's data isn't on the classpath");
        }
        Map<String, String> recipeFiles = new TreeMap<>();
        Map<String, String> tagFiles = new TreeMap<>();
        JarURLConnection connection = (JarURLConnection) marker.openConnection();
        connection.setUseCaches(false);
        try (JarFile jar = connection.getJarFile()) {
            Enumeration<JarEntry> entries = jar.entries();
            while (entries.hasMoreElements()) {
                JarEntry entry = entries.nextElement();
                String name = entry.getName();
                if (!name.endsWith(".json")) {
                    continue;
                }
                if (name.startsWith(RECIPES)) {
                    recipeFiles.put(name.substring(RECIPES.length(), name.length() - 5), read(jar, entry));
                } else if (name.startsWith(ITEM_TAGS)) {
                    tagFiles.put(name.substring(ITEM_TAGS.length(), name.length() - 5), read(jar, entry));
                }
            }
        }
        return parse(recipeFiles, tagFiles);
    }

    /** Builds a book from file contents keyed by path, as they sit under the recipe and item tag folders. */
    public static RecipeBook parse(Map<String, String> recipeFiles, Map<String, String> tagFiles) {
        RecipeBook book = new RecipeBook();
        tagFiles.forEach((path, json) -> book.rawTags.put("minecraft:" + path, JsonParser.parseString(json).getAsJsonObject()));
        book.rawTags.keySet().forEach(book::tag);
        book.resolvedTags.values().forEach(book.knownItems::addAll);
        recipeFiles.forEach((path, json) -> {
            Entry entry = book.entry("minecraft:" + path, JsonParser.parseString(json).getAsJsonObject());
            if (entry != null) {
                book.recipes.put(entry.id(), entry);
                book.knownItems.add(entry.result());
                entry.slots().forEach(book.knownItems::addAll);
            }
        });
        return book;
    }

    public List<Entry> recipes() {
        return List.copyOf(recipes.values());
    }

    public List<Entry> recipes(Kind kind) {
        return recipes.values().stream().filter(entry -> entry.kind() == kind).toList();
    }

    public boolean knows(String item) {
        return knownItems.contains(item);
    }

    /** The items in an item tag, with the tags it includes opened up. */
    public List<String> tag(String id) {
        List<String> resolved = resolvedTags.get(id);
        if (resolved != null) {
            return resolved;
        }
        resolvedTags.put(id, List.of());
        JsonObject raw = rawTags.get(id);
        Set<String> items = new LinkedHashSet<>();
        if (raw != null) {
            for (JsonElement value : raw.getAsJsonArray("values")) {
                String name = value.isJsonObject() ? value.getAsJsonObject().get("id").getAsString() : value.getAsString();
                if (name.startsWith("#")) {
                    items.addAll(tag(name.substring(1)));
                } else {
                    items.add(name);
                }
            }
        }
        resolved = List.copyOf(items);
        resolvedTags.put(id, resolved);
        return resolved;
    }

    private Entry entry(String id, JsonObject json) {
        String type = json.get("type").getAsString();
        List<JsonElement> ingredients = new ArrayList<>();
        List<String> pattern = List.of();
        Kind kind;
        switch (type) {
            case "minecraft:crafting_shaped" -> {
                kind = Kind.CRAFTING;
                JsonObject key = json.getAsJsonObject("key");
                List<String> rows = new ArrayList<>();
                for (JsonElement row : json.getAsJsonArray("pattern")) {
                    rows.add(row.getAsString());
                    for (char symbol : row.getAsString().toCharArray()) {
                        if (symbol != ' ') {
                            ingredients.add(key.get(String.valueOf(symbol)));
                        }
                    }
                }
                pattern = List.copyOf(rows);
            }
            case "minecraft:crafting_shapeless" -> {
                kind = Kind.CRAFTING;
                json.getAsJsonArray("ingredients").forEach(ingredients::add);
            }
            case "minecraft:crafting_transmute" -> {
                kind = Kind.CRAFTING;
                ingredients.add(json.get("input"));
                ingredients.add(json.get("material"));
            }
            case "minecraft:stonecutting" -> {
                kind = Kind.STONECUTTING;
                ingredients.add(json.get("ingredient"));
            }
            case "minecraft:smelting", "minecraft:blasting", "minecraft:smoking", "minecraft:campfire_cooking" -> {
                kind = Kind.COOKING;
                ingredients.add(json.get("ingredient"));
            }
            case "minecraft:smithing_transform" -> {
                kind = Kind.SMITHING;
                ingredients.add(json.get("template"));
                ingredients.add(json.get("base"));
                ingredients.add(json.get("addition"));
            }
            default -> {
                // Special recipes (dyeing, map copying, fireworks, trims and the like) change an item's data rather
                // than turning one item into another, so they play no part in prices.
                return null;
            }
        }
        JsonObject result = json.getAsJsonObject("result");
        if (result == null || !result.has("id")) {
            // Map cloning keeps its input: it copies data and makes no new kind of item.
            return null;
        }
        int count = result.has("count") ? result.get("count").getAsInt() : 1;
        List<List<String>> slots = new ArrayList<>();
        List<String> rawSlots = new ArrayList<>();
        for (JsonElement ingredient : ingredients) {
            slots.add(ingredientItems(ingredient));
            rawSlots.add(rawIngredient(ingredient));
        }
        return new Entry(id, type, kind, List.copyOf(slots), List.copyOf(rawSlots), pattern, result.get("id").getAsString(), count);
    }

    private List<String> ingredientItems(JsonElement ingredient) {
        if (ingredient.isJsonArray()) {
            Set<String> items = new LinkedHashSet<>();
            for (JsonElement choice : ingredient.getAsJsonArray()) {
                items.addAll(ingredientItems(choice));
            }
            return List.copyOf(items);
        }
        String name = ingredient.getAsString();
        return name.startsWith("#") ? tag(name.substring(1)) : List.of(name);
    }

    private static String rawIngredient(JsonElement ingredient) {
        if (ingredient.isJsonArray()) {
            JsonArray choices = ingredient.getAsJsonArray();
            List<String> names = new ArrayList<>();
            choices.forEach(choice -> names.add(choice.getAsString()));
            return String.join(",", names);
        }
        return ingredient.getAsString();
    }

    private static String read(JarFile jar, JarEntry entry) throws IOException {
        try (InputStream input = jar.getInputStream(entry)) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
