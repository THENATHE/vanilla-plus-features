package com.thenathe.vanillaplus.portable;

/**
 * How to look inside and rebuild items that hold other items. Kept separate from Minecraft's item classes so the
 * path rules and write-back logic can be unit tested with plain objects.
 *
 * @param <S> the stack type
 */
public interface ItemTree<S> {
    boolean isEmpty(S stack);

    /** The stack stored at {@code index} inside {@code parent}, read as the given container kind, or null. */
    S child(S parent, int container, int index);

    /**
     * A copy of {@code parent} with {@code child} stored at {@code index}, or null when the parent can't hold it.
     * Container components are immutable, so every level above a change has to be rebuilt this way.
     */
    S withChild(S parent, int container, int index, S child);

    /** Same item, count and components. */
    boolean sameStack(S expected, S actual);

    /** A hash of the item and its components, used for fingerprints. */
    long contentHash(S stack);
}
