package com.thenathe.vanillaplus.portable;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;

/**
 * One opened shulker box, ender chest or crafting station item and everything needed to keep it honest: where it sits, the
 * stacks it was found in, and what to reopen when the player closes it.
 *
 * <p>The opened item is never moved. Each change is written back into the real item at once, and before every
 * click the session checks that the item and every stack above it are still the same stacks in the same
 * slots. If anything moved or changed behind its back the click is dropped and the screen closes, so nothing is
 * written into an item that has gone somewhere else.
 */
public final class PortableSession {
    private final ServerPlayer player;
    private final PortableKind kind;
    private final PortableRoot root;
    private final List<ContainerPath.Step> nestedSteps;
    private final ResourceKey<Level> dimension;
    private final boolean needsCarriedEnderChest;
    private final ParentScreen parent;
    private final boolean returnToInventory;
    private final ItemStack rootStack;
    private List<ItemStack> expectedChain;
    private boolean ended;

    PortableSession(ServerPlayer player, PortableKind kind, PortableRoot root, List<ContainerPath.Step> nestedSteps,
                    boolean needsCarriedEnderChest, ParentScreen parent, boolean returnToInventory, List<ItemStack> chain) {
        this.player = player;
        this.kind = kind;
        this.root = root;
        this.nestedSteps = List.copyOf(nestedSteps);
        this.dimension = player.level().dimension();
        this.needsCarriedEnderChest = needsCarriedEnderChest;
        this.parent = parent;
        this.returnToInventory = returnToInventory;
        this.rootStack = chain.getFirst();
        this.expectedChain = copies(chain);
    }

    public ServerPlayer player() {
        return player;
    }

    public PortableKind kind() {
        return kind;
    }

    public PortableRoot root() {
        return root;
    }

    public List<ContainerPath.Step> nestedSteps() {
        return nestedSteps;
    }

    public ParentScreen parent() {
        return parent;
    }

    public boolean returnToInventory() {
        return returnToInventory;
    }

    public boolean needsCarriedEnderChest() {
        return needsCarriedEnderChest;
    }

    /** The real stack in the root slot, as it was when the session opened. */
    public ItemStack rootStack() {
        return rootStack;
    }

    public ItemStack target() {
        return expectedChain.getLast();
    }

    public boolean ended() {
        return ended;
    }

    void end() {
        ended = true;
    }

    /** Whether {@code container} slot {@code slot} holds the opened item or one of the items around it. */
    public boolean isLockedSlot(Container container, int slot) {
        return root.isSlot(player, container, slot);
    }

    /** The player may still use this screen: alive, present, in the same dimension, with the feature on. */
    public boolean accessAllowed() {
        return !ended && reachable();
    }

    /**
     * Everything {@link #accessAllowed} checks except whether the screen has ended. A parent screen always ends
     * when the box opened from it takes its place, so this is what decides whether it may be opened again.
     */
    boolean reachable() {
        if (player.isRemoved() || !player.isAlive() || player.isSpectator()
                || player.level().dimension() != dimension || !kind.enabled()) {
            return false;
        }
        if (needsCarriedEnderChest && !EnderChestAccess.carriesEnderChest(player)) {
            return false;
        }
        return root.reachable(player);
    }

    /** The opened item and each stack around it are exactly where and what they were after the last change. */
    public boolean structureIntact() {
        ItemStack current = root.stack(player);
        if (current != rootStack || current.isEmpty()) {
            return false;
        }
        if (kind == PortableKind.CRAFTING_STATION && nestedSteps.isEmpty()) {
            // Nothing is ever written into a station item, and its count may change while it's open: picking one up
            // from the ground or a recipe book click that takes one for the grid.
            return ItemStack.isSameItemSameComponents(target(), current);
        }
        List<ItemStack> chain = PortableItems.RESOLVER.resolve(current, nestedSteps);
        return PortableItems.RESOLVER.unchanged(expectedChain, chain);
    }

    public boolean valid() {
        return accessAllowed() && structureIntact();
    }

    /** Saves new shulker box contents into the real item and every stack above it. */
    public boolean commitContents(List<ItemStack> contents) {
        return commitTarget(target -> target.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(contents)));
    }

    /**
     * Applies {@code edit} to the opened item and writes the result back up the chain into the root slot. Returns
     * false, writing nothing, if the items around it changed since the last write.
     */
    public boolean commitTarget(Consumer<ItemStack> edit) {
        if (!structureIntact()) {
            return false;
        }
        List<ItemStack> chain = PortableItems.RESOLVER.resolve(rootStack, nestedSteps);
        ItemStack newTarget = chain.getLast().copy();
        edit.accept(newTarget);
        if (nestedSteps.isEmpty()) {
            // The root slot holds the item itself: edit it in place so the slot keeps the same stack object.
            PortableItems.replaceComponents(rootStack, newTarget);
        } else {
            ItemStack rebuiltRoot = PortableItems.RESOLVER.rebuild(chain, nestedSteps, newTarget);
            if (rebuiltRoot == null) {
                return false;
            }
            PortableItems.replaceComponents(rootStack, rebuiltRoot);
        }
        root.markChanged(player);
        expectedChain = copies(PortableItems.RESOLVER.resolve(rootStack, nestedSteps));
        return true;
    }

    private static List<ItemStack> copies(List<ItemStack> chain) {
        return chain.stream().map(ItemStack::copy).toList();
    }
}
