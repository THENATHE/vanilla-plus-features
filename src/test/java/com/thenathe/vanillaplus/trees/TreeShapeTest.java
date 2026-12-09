package com.thenathe.vanillaplus.trees;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.thenathe.vanillaplus.trees.TreeShape.Kind;
import com.thenathe.vanillaplus.trees.TreeShape.Pos;
import com.thenathe.vanillaplus.trees.TreeShape.Result;
import com.thenathe.vanillaplus.trees.TreeShape.Verdict;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TreeShapeTest {
    private static final int MAX_LOGS = 256;
    private static final int MIN_LEAVES = 4;
    private static final int MAX_CANOPY = 512;
    private static final Pos CUT = new Pos(0, 1, 0);

    /** Air or ground everywhere, and whatever a test places. */
    private static final class World implements TreeShape.Terrain {
        private final Map<Pos, Kind> blocks = new HashMap<>();

        World set(int x, int y, int z, Kind kind) {
            blocks.put(new Pos(x, y, z), kind);
            return this;
        }

        World trunk(int x, int z, int fromY, int toY) {
            for (int y = fromY; y <= toY; y++) {
                set(x, y, z, Kind.TREE_LOG);
            }
            return this;
        }

        World canopy(int x, int y, int z, Kind leaves) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    for (int dy = 0; dy <= 1; dy++) {
                        Pos pos = new Pos(x + dx, y + dy, z + dz);
                        blocks.putIfAbsent(pos, leaves);
                    }
                }
            }
            return this;
        }

        @Override
        public Kind kindAt(int x, int y, int z) {
            Kind kind = blocks.get(new Pos(x, y, z));
            if (kind != null) {
                return kind;
            }
            return Kind.ALLOWED;
        }
    }

    /** An oak-like tree: five logs from the cut up, leaves round the top two. */
    private static World oak() {
        return new World().trunk(0, 0, 1, 5).canopy(0, 4, 0, Kind.NATURAL_LEAVES);
    }

    private static Result fellFromCut(World world) {
        world.blocks.remove(CUT);
        return TreeShape.find(world, CUT, false, MAX_LOGS, MIN_LEAVES, MAX_CANOPY);
    }

    @Test
    void aTreeFallsFromTheTopDown() {
        Result result = fellFromCut(oak());
        assertEquals(Verdict.TREE, result.verdict());
        assertEquals(4, result.logs().size());
        assertEquals(5, result.logs().getFirst().y());
        assertEquals(2, result.logs().getLast().y());
        assertTrue(result.naturalLeaves() >= MIN_LEAVES);
    }

    @Test
    void logsBelowTheCutStay() {
        World world = oak().trunk(0, 0, -2, 0);
        Result result = fellFromCut(world);
        assertTrue(result.logs().stream().allMatch(log -> log.y() > CUT.y()));
    }

    @Test
    void diagonalBranchesFallWithTheTree() {
        World world = oak().set(1, 4, 1, Kind.TREE_LOG).set(2, 5, 2, Kind.TREE_LOG);
        Result result = fellFromCut(world);
        assertEquals(Verdict.TREE, result.verdict());
        assertTrue(result.logs().contains(new Pos(2, 5, 2)));
    }

    @Test
    void aLogCabinIsLeftAlone() {
        // A wall of logs with planks between and no leaves.
        World world = new World().trunk(0, 0, 1, 4).trunk(1, 0, 1, 4).set(2, 2, 0, Kind.FOREIGN);
        assertEquals(Verdict.BUILT_ON, fellFromCut(world).verdict());
    }

    @Test
    void aTreeWithAPlacedLogAttachedIsLeftAlone() {
        World world = oak().set(1, 3, 0, Kind.PLACED_LOG);
        assertEquals(Verdict.BUILT_ON, fellFromCut(world).verdict());
    }

    @Test
    void aTreeTouchingSomethingBuiltIsLeftAlone() {
        World world = oak().set(0, 3, 1, Kind.FOREIGN);
        assertEquals(Verdict.BUILT_ON, fellFromCut(world).verdict());
    }

    @Test
    void aPillarOfLogsWithoutLeavesIsNotATree() {
        World world = new World().trunk(0, 0, 1, 6);
        assertEquals(Verdict.TOO_FEW_LEAVES, fellFromCut(world).verdict());
    }

    @Test
    void placedLeavesDontMakeATree() {
        World world = new World().trunk(0, 0, 1, 5).canopy(0, 4, 0, Kind.PLACED_LEAVES);
        assertEquals(Verdict.TOO_FEW_LEAVES, fellFromCut(world).verdict());
    }

    @Test
    void aTreeOverTheLimitDoesNotFallAtAll() {
        World world = new World().trunk(0, 0, 1, 40).canopy(0, 39, 0, Kind.NATURAL_LEAVES);
        world.blocks.remove(CUT);
        Result result = TreeShape.find(world, CUT, false, 20, MIN_LEAVES, MAX_CANOPY);
        assertEquals(Verdict.TOO_BIG, result.verdict());
        assertTrue(result.logs().isEmpty());
    }

    @Test
    void nothingAboveTheCutIsNotATree() {
        World world = new World().trunk(0, 0, 1, 1);
        assertEquals(Verdict.NOTHING_ABOVE, fellFromCut(world).verdict());
    }

    @Test
    void neighbouringTreesStayWhenOnlyLeavesTouch() {
        World world = oak().trunk(4, 0, 1, 5).canopy(4, 4, 0, Kind.NATURAL_LEAVES);
        Result result = fellFromCut(world);
        assertEquals(Verdict.TREE, result.verdict());
        assertTrue(result.logs().stream().allMatch(log -> log.x() == 0));
    }

    @Test
    void otherNaturalLogsMayTouchATree() {
        World world = oak().set(1, 2, 0, Kind.OTHER_LOG);
        Result result = fellFromCut(world);
        assertEquals(Verdict.TREE, result.verdict());
        assertEquals(4, result.logs().size());
    }

    @Test
    void aHugeFungusBringsItsCanopyDown() {
        World world = new World().trunk(0, 0, 1, 5).canopy(0, 4, 0, Kind.CANOPY);
        Result result = fellFromCut(world);
        assertEquals(Verdict.TREE, result.verdict());
        // A 5 by 5 by 2 crown, less the two trunk logs inside it.
        assertEquals(48, result.canopy().size());
    }

    @Test
    void measuringALogStillStandingCountsIt() {
        Result result = TreeShape.find(oak(), CUT, true, MAX_LOGS, MIN_LEAVES, 0);
        assertEquals(Verdict.TREE, result.verdict());
        assertEquals(5, result.logs().size());
    }

    @Test
    void biggerTreesTakeLongerUpToTheLimit() {
        assertEquals(1.0, TreeShape.chopSlowdown(1, 4.0), 1e-9);
        assertEquals(1.4, TreeShape.chopSlowdown(5, 4.0), 1e-9);
        assertEquals(4.0, TreeShape.chopSlowdown(200, 4.0), 1e-9);
        assertEquals(1.0, TreeShape.chopSlowdown(50, 0.5), 1e-9);
    }
}
