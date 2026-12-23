package com.thenathe.vanillaplus.pets;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagEntry;
import net.minecraft.tags.TagLoader;
import org.junit.jupiter.api.Test;

class SwiftFlightTest {
    private static final Identifier NON_TREASURE = Identifier.withDefaultNamespace("non_treasure");

    private static List<TagLoader.EntryWithSource> entries(TagEntry... entries) {
        List<TagLoader.EntryWithSource> list = new ArrayList<>();
        for (TagEntry entry : entries) {
            list.add(new TagLoader.EntryWithSource(entry, "test"));
        }
        return list;
    }

    @Test
    void onlyTheEnchantmentItselfLeavesOnlyTheTagItIsOfferedFrom() {
        TagEntry swiftFlight = TagEntry.element(SwiftFlight.ID);
        TagEntry sharpness = TagEntry.element(Identifier.withDefaultNamespace("sharpness"));
        TagEntry sameNamedTag = TagEntry.tag(SwiftFlight.ID);
        Identifier other = Identifier.fromNamespaceAndPath("temper", "becomes_swiftness");
        Map<Identifier, List<TagLoader.EntryWithSource>> tags = new HashMap<>();
        tags.put(NON_TREASURE, entries(sharpness, swiftFlight, sameNamedTag));
        tags.put(other, entries(swiftFlight));

        SwiftFlight.removeFromSources(tags);
        assertEquals(entries(sharpness, sameNamedTag), tags.get(NON_TREASURE));
        assertEquals(entries(swiftFlight), tags.get(other));
    }

    @Test
    void otherKindsOfTagsAreLeftAlone() {
        Map<Identifier, List<TagLoader.EntryWithSource>> tags = new HashMap<>();
        SwiftFlight.removeFromSources(tags);
        assertEquals(Map.of(), tags);
    }

    @Test
    void withoutTemperNothingIsTakenOut() {
        Map<Identifier, List<TagLoader.EntryWithSource>> tags = new HashMap<>();
        tags.put(NON_TREASURE, entries(TagEntry.element(SwiftFlight.ID)));
        SwiftFlight.leaveSourcesToTemper(tags);
        assertEquals(1, tags.get(NON_TREASURE).size());
    }
}
