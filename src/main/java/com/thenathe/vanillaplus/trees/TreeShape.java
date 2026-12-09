package com.thenathe.vanillaplus.trees;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Decides whether the logs above a cut look like a tree, and which logs fall. It sees the world only through
 * {@link Terrain}, so the rules can be tested without one.
 *
 * <ul>
 * <li>Tree logs (the same kind as the one cut) connected to the cut in any of the 26 directions, at or above its
 * height, fall. Logs below the cut stay.</li>
 * <li>Every falling log must touch only blocks that may touch a tree. A log a player placed, or any other block that
 * isn't on the allowed list, means the logs are part of a build and nothing falls.</li>
 * <li>At least a set number of natural leaves (or, for huge fungi, wart blocks) must touch the falling logs.</li>
 * <li>A tree with more logs than the limit doesn't fall at all.</li>
 * </ul>
 */
public final class TreeShape {
    /** What a block means to the shape test. */
    public enum Kind {
        /** A log of the kind being cut that no player placed. */
        TREE_LOG,
        /** Any log a player placed. */
        PLACED_LOG,
        /** A natural log of another kind; it may touch a tree but doesn't fall with it. */
        OTHER_LOG,
        /** Leaves that grew there. */
        NATURAL_LEAVES,
        /** Leaves a player placed; they may touch a tree but don't count as its canopy. */
        PLACED_LEAVES,
        /** A huge fungus's wart blocks and shroomlights: counted as leaves and broken with the stems. */
        CANOPY,
        /** Air, plants, soil and anything else on the "may touch a tree" list. */
        ALLOWED,
        /** Anything else: the logs are part of something built. */
        FOREIGN
    }

    public interface Terrain {
        Kind kindAt(int x, int y, int z);
    }

    public enum Verdict { TREE, NOTHING_ABOVE, TOO_BIG, BUILT_ON, TOO_FEW_LEAVES }

    public record Pos(int x, int y, int z) {
        Pos offset(int dx, int dy, int dz) {
            return new Pos(x + dx, y + dy, z + dz);
        }
    }

    /**
     * @param logs the logs that fall, highest first; empty unless the verdict is {@link Verdict#TREE}
     * @param canopy wart blocks and shroomlights that fall with them
     */
    public record Result(Verdict verdict, List<Pos> logs, List<Pos> canopy, int naturalLeaves) {
        public boolean fells() {
            return verdict == Verdict.TREE;
        }
    }

    /** Each log past the first adds this much to the time it takes to chop a tree down. */
    public static final double SLOWDOWN_PER_EXTRA_LOG = 0.1;

    private static final int[][] FACES ={{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    private TreeShape() {
    }

    /**
     * @param cut where the cut is (the log being broken, or about to be)
     * @param includeCut whether the cut log itself is still there and counts among the logs
     * @param maxLogs the most logs a tree may have, the cut log included
     * @param minLeaves the fewest natural leaves that must touch the falling logs
     * @param maxCanopy the most wart blocks and shroomlights that fall with a huge fungus
     */
    public static Result find(Terrain terrain, Pos cut, boolean includeCut, int maxLogs, int minLeaves, int maxCanopy) {
        Set<Pos> visited = new HashSet<>();
        Deque<Pos> queue = new ArrayDeque<>();
        visited.add(cut);
        if (includeCut) {
            queue.add(cut);
        } else {
            addTreeNeighbours(terrain, cut, cut.y(), visited, queue);
        }
        List<Pos> logs = new ArrayList<>();
        int limit = includeCut ? maxLogs : maxLogs - 1;
        while (!queue.isEmpty()) {
            Pos log = queue.poll();
            logs.add(log);
            if (logs.size() > limit) {
                return verdict(Verdict.TOO_BIG, 0);
            }
            addTreeNeighbours(terrain, log, cut.y(), visited, queue);
        }
        if (logs.isEmpty()) {
            return verdict(Verdict.NOTHING_ABOVE, 0);
        }

        Set<Pos> felled = new HashSet<>(logs);
        felled.add(cut);
        Set<Pos> leaves = new HashSet<>();
        Set<Pos> canopyStart = new HashSet<>();
        for (Pos log : logs) {
            for (int[] face : FACES) {
                Pos side = log.offset(face[0], face[1], face[2]);
                if (felled.contains(side)) {
                    continue;
                }
                switch (terrain.kindAt(side.x(), side.y(), side.z())) {
                    case PLACED_LOG, FOREIGN -> {
                        return verdict(Verdict.BUILT_ON, leaves.size());
                    }
                    case NATURAL_LEAVES -> leaves.add(side);
                    case CANOPY -> {
                        leaves.add(side);
                        canopyStart.add(side);
                    }
                    default -> {
                    }
                }
            }
        }
        if (leaves.size() < minLeaves) {
            return verdict(Verdict.TOO_FEW_LEAVES, leaves.size());
        }
        logs.sort(Comparator.comparingInt(Pos::y).reversed());
        return new Result(Verdict.TREE, logs, canopy(terrain, canopyStart, maxCanopy), leaves.size());
    }

    /**
     * How many times longer each log of a tree takes to chop when chopping it fells the tree: one more tenth for each
     * log past the first, up to {@code maxSlowdown}.
     */
    public static double chopSlowdown(int logs, double maxSlowdown) {
        return Math.clamp(1 + SLOWDOWN_PER_EXTRA_LOG * (logs - 1), 1, Math.max(1, maxSlowdown));
    }

    private static void addTreeNeighbours(Terrain terrain, Pos from, int lowestY, Set<Pos> visited, Deque<Pos> queue) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    Pos next = from.offset(dx, dy, dz);
                    if (next.y() < lowestY || !visited.add(next)) {
                        continue;
                    }
                    if (terrain.kindAt(next.x(), next.y(), next.z()) == Kind.TREE_LOG) {
                        queue.add(next);
                    }
                }
            }
        }
    }

    /** The wart blocks and shroomlights joined to the ones touching the stems, up to the limit. */
    private static List<Pos> canopy(Terrain terrain, Set<Pos> start, int maxCanopy) {
        List<Pos> canopy = new ArrayList<>();
        Set<Pos> seen = new HashSet<>(start);
        Deque<Pos> queue = new ArrayDeque<>(start);
        while (!queue.isEmpty() && canopy.size() < maxCanopy) {
            Pos block = queue.poll();
            canopy.add(block);
            for (int[] face : FACES) {
                Pos next = block.offset(face[0], face[1], face[2]);
                if (seen.add(next) && terrain.kindAt(next.x(), next.y(), next.z()) == Kind.CANOPY) {
                    queue.add(next);
                }
            }
        }
        return canopy;
    }

    private static Result verdict(Verdict verdict, int leaves) {
        return new Result(verdict, List.of(), List.of(), leaves);
    }
}
