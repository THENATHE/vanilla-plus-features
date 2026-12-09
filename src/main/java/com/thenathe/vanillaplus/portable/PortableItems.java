package com.thenathe.vanillaplus.portable;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.component.TypedDataComponent;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.ShulkerBoxBlock;

/** Recognises the items that can be opened or nested, and reads and rebuilds their contents. */
public final class PortableItems implements ItemTree<ItemStack> {
    public static final int SHULKER_SIZE = 27;
    public static final PortableItems TREE = new PortableItems();
    public static final PathResolver<ItemStack> RESOLVER = new PathResolver<>(TREE);

    private PortableItems() {
    }

    public static boolean isShulkerBox(ItemStack stack) {
        return stack.getItem() instanceof BlockItem blockItem && blockItem.getBlock() instanceof ShulkerBoxBlock;
    }

    public static boolean isEnderChest(ItemStack stack) {
        return stack.is(Items.ENDER_CHEST);
    }

    public static boolean isBundle(ItemStack stack) {
        return stack.has(DataComponents.BUNDLE_CONTENTS);
    }

    /** The 27 slots of a shulker box item, padded with empty stacks. */
    public static NonNullList<ItemStack> shulkerContents(ItemStack box) {
        ItemContainerContents contents = box.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
        NonNullList<ItemStack> slots = NonNullList.withSize(Math.max(SHULKER_SIZE, contents.size()), ItemStack.EMPTY);
        contents.copyInto(slots);
        return slots;
    }

    /**
     * Gives {@code into} exactly the components of {@code from} without replacing the stack object, so the slot
     * that holds it keeps the same stack and its identity check still works.
     */
    public static void replaceComponents(ItemStack into, ItemStack from) {
        List<DataComponentType<?>> dropped = new ArrayList<>();
        for (TypedDataComponent<?> component : into.getComponents()) {
            if (!from.has(component.type())) {
                dropped.add(component.type());
            }
        }
        dropped.forEach(into::remove);
        into.applyComponents(from.getComponents());
    }

    @Override
    public boolean isEmpty(ItemStack stack) {
        return stack.isEmpty();
    }

    @Override
    public ItemStack child(ItemStack parent, int container, int index) {
        if (container == ContainerPath.SHULKER_BOX && isShulkerBox(parent)) {
            ItemContainerContents contents = parent.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
            if (index >= contents.size()) {
                return null;
            }
            return contents.itemCopies().skip(index).findFirst().orElse(null);
        }
        if (container == ContainerPath.BUNDLE) {
            BundleContents contents = parent.get(DataComponents.BUNDLE_CONTENTS);
            if (contents == null || index >= contents.size()) {
                return null;
            }
            return contents.items().get(index).create();
        }
        return null;
    }

    @Override
    public ItemStack withChild(ItemStack parent, int container, int index, ItemStack child) {
        if (container == ContainerPath.SHULKER_BOX && isShulkerBox(parent)) {
            NonNullList<ItemStack> slots = shulkerContents(parent);
            if (index >= slots.size()) {
                return null;
            }
            slots.set(index, child);
            ItemStack rebuilt = parent.copy();
            rebuilt.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(slots));
            return rebuilt;
        }
        if (container == ContainerPath.BUNDLE && !child.isEmpty()) {
            BundleContents contents = parent.get(DataComponents.BUNDLE_CONTENTS);
            if (contents == null || index >= contents.size()) {
                return null;
            }
            // Bundle contents are immutable, so the list is rebuilt with the one entry replaced, keeping the order.
            List<ItemStackTemplate> items = new ArrayList<>(contents.items());
            items.set(index, ItemStackTemplate.fromNonEmptyStack(child));
            ItemStack rebuilt = parent.copy();
            rebuilt.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(items));
            return rebuilt;
        }
        return null;
    }

    @Override
    public boolean sameStack(ItemStack expected, ItemStack actual) {
        return ItemStack.matches(expected, actual);
    }

    @Override
    public long contentHash(ItemStack stack) {
        return ItemStack.hashItemAndComponents(stack);
    }
}
