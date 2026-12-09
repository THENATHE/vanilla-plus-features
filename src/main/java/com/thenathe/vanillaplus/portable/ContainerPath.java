package com.thenathe.vanillaplus.portable;

import java.util.List;

/**
 * Where a shulker box or ender chest item sits, as the wheel protocol describes it: a first step into the
 * player's inventory or ender chest, then up to three steps into bundles and shulker boxes held there.
 * The last step addresses the box or ender chest item itself.
 */
public record ContainerPath(List<Step> steps) {
    public static final int MAX_STEPS = 4;

    public static final int PLAYER_INVENTORY = 0;
    public static final int ENDER_CHEST = 1;
    public static final int BUNDLE = 2;
    public static final int SHULKER_BOX = 3;

    /** The highest valid index for each container kind; generous enough for modded inventories. */
    private static final int MAX_INVENTORY_INDEX = 40;
    private static final int MAX_ENDER_INDEX = 26;
    public static final int MAX_NESTED_INDEX = 255;

    public record Step(int container, int index) {
    }

    public ContainerPath {
        steps = List.copyOf(steps);
    }

    public static ContainerPath of(Step... steps) {
        return new ContainerPath(List.of(steps));
    }

    public Step first() {
        return steps.getFirst();
    }

    public int depth() {
        return steps.size();
    }

    /** The path one level up, or null at the root. */
    public ContainerPath parent() {
        return steps.size() <= 1 ? null : new ContainerPath(steps.subList(0, steps.size() - 1));
    }

    public ContainerPath child(Step step) {
        var extended = new java.util.ArrayList<>(steps);
        extended.add(step);
        return new ContainerPath(extended);
    }

    /**
     * Checks the shape rules of the protocol without looking at any items: 1 to 4 steps, the first into the
     * player inventory or ender chest, every later one into a bundle or shulker box, indices in range.
     */
    public boolean isWellFormed() {
        if (steps.isEmpty() || steps.size() > MAX_STEPS) {
            return false;
        }
        for (int position = 0; position < steps.size(); position++) {
            Step step = steps.get(position);
            if (step.index() < 0) {
                return false;
            }
            if (position == 0) {
                boolean validRoot = step.container() == PLAYER_INVENTORY && isInventoryIndex(step.index())
                        || step.container() == ENDER_CHEST && step.index() <= MAX_ENDER_INDEX;
                if (!validRoot) {
                    return false;
                }
            } else if (step.container() != BUNDLE && step.container() != SHULKER_BOX || step.index() > MAX_NESTED_INDEX) {
                return false;
            }
        }
        return true;
    }

    /** Main inventory (0 to 35) and offhand (40); armor slots hold no boxes worth opening. */
    private static boolean isInventoryIndex(int index) {
        return index <= 35 || index == MAX_INVENTORY_INDEX;
    }

    public boolean startsInEnderChest() {
        return !steps.isEmpty() && first().container() == ENDER_CHEST;
    }
}
