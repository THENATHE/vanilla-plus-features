package com.thenathe.vanillaplus.portable;

import java.util.ArrayList;
import java.util.List;

/**
 * Follows a path from a root stack down to its target and writes a changed target back up the chain.
 *
 * <p>A chain is the list of stacks the path passes through: the root (the stack in the inventory or ender chest
 * slot) first and the target last. The steps here are the nested steps only, the ones after the root step.
 */
public final class PathResolver<S> {
    private final ItemTree<S> tree;

    public PathResolver(ItemTree<S> tree) {
        this.tree = tree;
    }

    /** The chain from {@code root} to the target, or null when any level is missing or empty. */
    public List<S> resolve(S root, List<ContainerPath.Step> nestedSteps) {
        if (root == null || tree.isEmpty(root)) {
            return null;
        }
        List<S> chain = new ArrayList<>(nestedSteps.size() + 1);
        chain.add(root);
        S current = root;
        for (ContainerPath.Step step : nestedSteps) {
            current = tree.child(current, step.container(), step.index());
            if (current == null || tree.isEmpty(current)) {
                return null;
            }
            chain.add(current);
        }
        return chain;
    }

    /**
     * Rebuilds every level above the target so it holds {@code newTarget}, and returns the new root.
     * Returns null when a level refuses the change; the caller then writes nothing.
     */
    public S rebuild(List<S> chain, List<ContainerPath.Step> nestedSteps, S newTarget) {
        if (chain.size() != nestedSteps.size() + 1) {
            throw new IllegalArgumentException("The chain must have one more level than there are nested steps");
        }
        S replacement = newTarget;
        for (int level = nestedSteps.size() - 1; level >= 0; level--) {
            ContainerPath.Step step = nestedSteps.get(level);
            replacement = tree.withChild(chain.get(level), step.container(), step.index(), replacement);
            if (replacement == null) {
                return null;
            }
        }
        return replacement;
    }

    /** True when every level of {@code actual} is still the same stack as recorded in {@code expected}. */
    public boolean unchanged(List<S> expected, List<S> actual) {
        if (expected == null || actual == null || expected.size() != actual.size()) {
            return false;
        }
        for (int level = 0; level < expected.size(); level++) {
            if (!tree.sameStack(expected.get(level), actual.get(level))) {
                return false;
            }
        }
        return true;
    }

    /**
     * An opaque value derived from the target and every stack above it. A client echoes it back with an open
     * request, and the request is refused as stale when the items have changed since the list was sent.
     */
    public long fingerprint(List<S> chain) {
        long hash = 0x9E3779B97F4A7C15L;
        for (int level = 0; level < chain.size(); level++) {
            hash = mix(hash ^ tree.contentHash(chain.get(level)) ^ ((long) level << 56));
        }
        return hash;
    }

    /** A 64-bit finalizer (from SplitMix64) so nearby inputs spread across the whole range. */
    private static long mix(long value) {
        value = (value ^ (value >>> 30)) * 0xBF58476D1CE4E5B9L;
        value = (value ^ (value >>> 27)) * 0x94D049BB133111EBL;
        return value ^ (value >>> 31);
    }
}
