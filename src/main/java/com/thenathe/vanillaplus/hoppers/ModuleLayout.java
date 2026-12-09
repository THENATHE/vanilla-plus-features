package com.thenathe.vanillaplus.hoppers;

/**
 * Which modules a hopper holds in their working slots, as one byte, and the slot rules that follow from it. Slots
 * are the game's indexes 0 to 4; players see them as slots 1 to 5.
 *
 * <ul>
 * <li>A pull module works only in slot 2. It locks slot 2.</li>
 * <li>A filter module works only in slot 3. It locks slots 3 and 4; slot 4 holds the filter item.</li>
 * <li>A locked slot is one automation can neither fill nor empty. Players still take from it by hand.</li>
 * <li>A slot whose module is absent is an ordinary slot, so a hopper with no module follows vanilla exactly.</li>
 * </ul>
 */
public final class ModuleLayout {
    public static final int SLOTS = 5;
    public static final int PULL_SLOT = 2;
    public static final int FILTER_SLOT = 3;
    public static final int FILTER_ITEM_SLOT = 4;

    public static final byte NONE = 0;
    public static final byte PULL = 1;
    public static final byte FILTER = 2;
    public static final byte PULL_AND_FILTER = PULL | FILTER;

    /** Marks a stack that is not a module, for the rules below that take a module's slot. */
    public static final int NOT_A_MODULE = -1;

    private ModuleLayout() {
    }

    public static byte of(boolean pullModuleInSlot, boolean filterModuleInSlot) {
        return (byte) ((pullModuleInSlot ? PULL : NONE) | (filterModuleInSlot ? FILTER : NONE));
    }

    public static boolean pulls(byte layout) {
        return (layout & PULL) != 0;
    }

    public static boolean filters(byte layout) {
        return (layout & FILTER) != 0;
    }

    /** Whether automation must leave this slot alone. */
    public static boolean locked(byte layout, int slot) {
        return pulls(layout) && slot == PULL_SLOT
                || filters(layout) && (slot == FILTER_SLOT || slot == FILTER_ITEM_SLOT);
    }

    /**
     * Whether automation (a hopper pushing or pulling, a hopper minecart, a pipe) may take from this slot. The filter
     * slot is the one exception to its lock: extra items left there from before the filter module went in leave one
     * at a time until only the filter item is left.
     */
    public static boolean automationMayTake(byte layout, int slot, int count) {
        if (!locked(layout, slot)) {
            return true;
        }
        return slot == FILTER_ITEM_SLOT && filters(layout) && count > 1;
    }

    /**
     * Whether automation may put an item that is not a module into this slot. With a filter module the item must
     * match the filter item, and with no filter item set nothing may enter at all.
     */
    public static boolean automationMayInsert(byte layout, int slot, boolean filterItemSet, boolean matchesFilter) {
        if (locked(layout, slot)) {
            return false;
        }
        return !filters(layout) || filterItemSet && matchesFilter;
    }

    /**
     * Whether a player may place a stack in this slot by hand. A module goes only into its own slot; anything else
     * may go anywhere a player can reach, whatever the filter says, so a player can always clear or prime a hopper.
     *
     * @param moduleSlot the stack's module slot, or {@link #NOT_A_MODULE}
     */
    public static boolean playerMayPlace(int moduleSlot, int slot) {
        return moduleSlot == NOT_A_MODULE || moduleSlot == slot;
    }

    /** How many of a stack a player may put in this slot: one module, and one filter item. */
    public static int playerMaxStack(byte layout, int moduleSlot, int slot, int vanillaMax) {
        if (moduleSlot != NOT_A_MODULE || filters(layout) && slot == FILTER_ITEM_SLOT) {
            return Math.min(1, vanillaMax);
        }
        return vanillaMax;
    }

    /**
     * Whether shift-clicking a stack from the inventory may move it into this slot. Modules go only to their own
     * slot; other items skip the locked slots, so shift-clicking never sets a filter item.
     */
    public static boolean shiftClickTarget(byte layout, int moduleSlot, int slot) {
        if (moduleSlot != NOT_A_MODULE) {
            return moduleSlot == slot;
        }
        return !locked(layout, slot);
    }
}
