package com.thenathe.vanillaplus.portable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Path following and write-back, with plain records standing in for item stacks. */
class PathResolverTest {
    /** An immutable stand-in for an item stack: a name, a count, and children by container kind and index. */
    record Item(String name, int count, int kind, Map<Integer, Item> children) {
        static Item plain(String name) {
            return new Item(name, 1, -1, Map.of());
        }

        static Item holding(String name, int kind, Map<Integer, Item> children) {
            return new Item(name, 1, kind, Map.copyOf(children));
        }

        boolean isEmpty() {
            return count <= 0;
        }
    }

    static final ItemTree<Item> TREE = new ItemTree<>() {
        @Override
        public boolean isEmpty(Item stack) {
            return stack.isEmpty();
        }

        @Override
        public Item child(Item parent, int container, int index) {
            return parent.kind() == container ? parent.children().get(index) : null;
        }

        @Override
        public Item withChild(Item parent, int container, int index, Item child) {
            if (parent.kind() != container || !parent.children().containsKey(index)) {
                return null;
            }
            Map<Integer, Item> children = new HashMap<>(parent.children());
            children.put(index, child);
            return Item.holding(parent.name(), parent.kind(), children);
        }

        @Override
        public boolean sameStack(Item expected, Item actual) {
            return expected.equals(actual);
        }

        @Override
        public long contentHash(Item stack) {
            return stack.hashCode();
        }
    };

    static final PathResolver<Item> RESOLVER = new PathResolver<>(TREE);

    static ContainerPath.Step bundle(int index) {
        return new ContainerPath.Step(ContainerPath.BUNDLE, index);
    }

    static ContainerPath.Step box(int index) {
        return new ContainerPath.Step(ContainerPath.SHULKER_BOX, index);
    }

    // A shulker box holding a bundle at slot 4 that holds an ender chest at index 1.
    final Item enderChest = Item.plain("ender_chest");
    final Item innerBundle = Item.holding("bundle", ContainerPath.BUNDLE, Map.of(0, Item.plain("stick"), 1, enderChest));
    final Item outerBox = Item.holding("shulker_box", ContainerPath.SHULKER_BOX, Map.of(4, innerBundle, 5, Item.plain("dirt")));
    final List<ContainerPath.Step> toEnderChest = List.of(box(4), bundle(1));

    @Test
    void resolvesEveryLevelOfANestedPath() {
        List<Item> chain = RESOLVER.resolve(outerBox, toEnderChest);
        assertEquals(List.of(outerBox, innerBundle, enderChest), chain);
    }

    @Test
    void anEmptyRootTargetsNothing() {
        assertNull(RESOLVER.resolve(new Item("air", 0, -1, Map.of()), List.of()));
        assertNull(RESOLVER.resolve(null, List.of()));
    }

    @Test
    void aStepIntoTheWrongKindOfContainerFindsNothing() {
        assertNull(RESOLVER.resolve(outerBox, List.of(bundle(4))));
        assertNull(RESOLVER.resolve(outerBox, List.of(box(4), box(1))));
    }

    @Test
    void aMissingIndexFindsNothing() {
        assertNull(RESOLVER.resolve(outerBox, List.of(box(9))));
        assertNull(RESOLVER.resolve(outerBox, List.of(box(4), bundle(7))));
    }

    @Test
    void writeBackRebuildsEveryLevelAndLeavesSiblingsAlone() {
        List<Item> chain = RESOLVER.resolve(outerBox, toEnderChest);
        Item changed = Item.plain("ender_chest_renamed");
        Item newRoot = RESOLVER.rebuild(chain, toEnderChest, changed);

        assertNotNull(newRoot);
        assertEquals(List.of(newRoot, RESOLVER.resolve(newRoot, List.of(box(4))).get(1), changed),
                RESOLVER.resolve(newRoot, toEnderChest));
        assertEquals(Item.plain("dirt"), newRoot.children().get(5));
        assertEquals(Item.plain("stick"), newRoot.children().get(4).children().get(0));
        // The original stacks are immutable and untouched.
        assertEquals(enderChest, outerBox.children().get(4).children().get(1));
    }

    @Test
    void writeBackAtTheRootIsTheNewTargetItself() {
        Item replacement = Item.plain("shulker_box_with_new_contents");
        assertEquals(replacement, RESOLVER.rebuild(List.of(outerBox), List.of(), replacement));
    }

    @Test
    void writeBackRefusedByALevelWritesNothing() {
        List<Item> chain = List.of(outerBox, innerBundle, enderChest);
        // A step that no longer fits its parent: the rebuild gives up instead of guessing.
        assertNull(RESOLVER.rebuild(chain, List.of(box(4), bundle(3)), Item.plain("x")));
    }

    @Test
    void rebuildRejectsAChainOfTheWrongLength() {
        try {
            RESOLVER.rebuild(List.of(outerBox), toEnderChest, enderChest);
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError("A chain shorter than the path must be rejected");
    }

    @Test
    void unchangedNoticesAnyLevelThatMoved() {
        List<Item> expected = RESOLVER.resolve(outerBox, toEnderChest);
        assertTrue(RESOLVER.unchanged(expected, RESOLVER.resolve(outerBox, toEnderChest)));

        Item boxWithMovedBundle = Item.holding("shulker_box", ContainerPath.SHULKER_BOX, Map.of(4, Item.plain("dirt"), 5, innerBundle));
        assertFalse(RESOLVER.unchanged(expected, RESOLVER.resolve(boxWithMovedBundle, toEnderChest)));

        Item boxWithChangedBundle = Item.holding("shulker_box", ContainerPath.SHULKER_BOX,
                Map.of(4, Item.holding("bundle", ContainerPath.BUNDLE, Map.of(0, Item.plain("stone"), 1, enderChest)), 5, Item.plain("dirt")));
        assertFalse(RESOLVER.unchanged(expected, RESOLVER.resolve(boxWithChangedBundle, toEnderChest)));

        assertFalse(RESOLVER.unchanged(expected, null));
        assertFalse(RESOLVER.unchanged(expected, List.of(outerBox)));
    }

    @Test
    void fingerprintFollowsEveryLevel() {
        List<Item> chain = RESOLVER.resolve(outerBox, toEnderChest);
        long fingerprint = RESOLVER.fingerprint(chain);
        assertEquals(fingerprint, RESOLVER.fingerprint(RESOLVER.resolve(outerBox, toEnderChest)));

        Item otherDirt = Item.holding("shulker_box", ContainerPath.SHULKER_BOX, Map.of(4, innerBundle, 5, Item.plain("gravel")));
        assertNotEquals(fingerprint, RESOLVER.fingerprint(RESOLVER.resolve(otherDirt, toEnderChest)));

        Item renamedTarget = Item.holding("shulker_box", ContainerPath.SHULKER_BOX, Map.of(4,
                Item.holding("bundle", ContainerPath.BUNDLE, Map.of(0, Item.plain("stick"), 1, Item.plain("ender_chest_2"))),
                5, Item.plain("dirt")));
        assertNotEquals(fingerprint, RESOLVER.fingerprint(RESOLVER.resolve(renamedTarget, toEnderChest)));
    }

    @Test
    void fingerprintDependsOnDepthNotJustTheItems() {
        Item same = Item.plain("same");
        assertNotEquals(RESOLVER.fingerprint(List.of(same)), RESOLVER.fingerprint(List.of(same, same)));
    }
}
