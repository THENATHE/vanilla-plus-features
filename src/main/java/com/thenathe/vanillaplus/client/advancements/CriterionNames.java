package com.thenathe.vanillaplus.client.advancements;

import java.util.Locale;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Readable names for advancement parts. Vanilla names most parts after the thing they ask for ("minecraft:pig",
 * "minecraft:plains"), so those use the game's own translated name; anything else is tidied into words.
 */
final class CriterionNames {
    private static final String[] TRANSLATION_PREFIXES = {"biome", "entity", "item", "block", "effect", "enchantment",
            "trim_pattern", "trim_material", "painting", "jukebox_song"};

    private CriterionNames() {
    }

    static Component describe(String criterion) {
        Identifier id = criterion.indexOf(':') > 0 ? Identifier.tryParse(criterion) : null;
        if (id != null) {
            if (BuiltInRegistries.ITEM.containsKey(id)) {
                return Component.translatable(BuiltInRegistries.ITEM.getValue(id).getDescriptionId());
            }
            if (BuiltInRegistries.ENTITY_TYPE.containsKey(id)) {
                return BuiltInRegistries.ENTITY_TYPE.getValue(id).getDescription();
            }
            Language language = Language.getInstance();
            for (String prefix : TRANSLATION_PREFIXES) {
                String key = prefix + "." + id.getNamespace() + "." + id.getPath().replace('/', '.');
                if (language.has(key)) {
                    return Component.translatable(key);
                }
            }
        }
        return Component.literal(prettify(criterion));
    }

    /** "minecraft:used_totem" and "used_totem" both become "Used totem". */
    static String prettify(String criterion) {
        String name = criterion;
        int separator = Math.max(name.lastIndexOf(':'), name.lastIndexOf('/'));
        if (separator >= 0 && separator < name.length() - 1) {
            name = name.substring(separator + 1);
        }
        name = name.replace('_', ' ').replace('.', ' ').trim();
        if (name.isEmpty()) {
            return criterion;
        }
        return name.substring(0, 1).toUpperCase(Locale.ROOT) + name.substring(1);
    }
}
