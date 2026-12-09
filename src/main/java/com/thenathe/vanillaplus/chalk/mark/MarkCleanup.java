package com.thenathe.vanillaplus.chalk.mark;

import com.thenathe.vanillaplus.config.ServerConfig;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Removes marks whose supporting face is gone or whose space has been filled.
 *
 * <p>Every block change in a loaded chunk passes through {@link #blockChanged}, whatever caused it:
 * mining, explosions, pistons, fire, commands, endermen or other mods. Changes near a mark are noted,
 * and the marks are checked once at the end of the level's tick, when the dust has settled.
 */
public final class MarkCleanup {
    private static final Map<ResourceKey<Level>, LongSet> CHANGED = new HashMap<>();

    private MarkCleanup() {
    }

    public static void blockChanged(ServerLevel level, BlockPos pos) {
        CHANGED.computeIfAbsent(level.dimension(), key -> new LongOpenHashSet()).add(pos.asLong());
    }

    public static void endOfTick(ServerLevel level) {
        LongSet changed = CHANGED.get(level.dimension());
        if (changed == null || changed.isEmpty()) {
            return;
        }
        LongSet spaces = new LongOpenHashSet();
        BlockPos.MutableBlockPos neighbour = new BlockPos.MutableBlockPos();
        for (LongIterator iterator = changed.iterator(); iterator.hasNext(); ) {
            long packed = iterator.nextLong();
            spaces.add(packed);
            BlockPos pos = BlockPos.of(packed);
            for (Direction direction : Direction.values()) {
                spaces.add(neighbour.setWithOffset(pos, direction).asLong());
            }
        }
        changed.clear();
        for (LongIterator iterator = spaces.iterator(); iterator.hasNext(); ) {
            check(level, BlockPos.of(iterator.nextLong()));
        }
    }

    public static void clear() {
        CHANGED.clear();
    }

    /** Looks at all of a chunk's marks at the end of the tick, as if the blocks around them had changed. */
    public static void recheckChunk(ServerLevel level, LevelChunk chunk) {
        ChunkMarks marks = chunk.getAttached(Marks.ATTACHMENT);
        if (marks == null) {
            return;
        }
        for (Mark mark : marks.all()) {
            blockChanged(level, mark.space());
        }
    }

    private static void check(ServerLevel level, BlockPos space) {
        ChunkMarks marks = Marks.containing(level, space);
        if (marks == null || !marks.hasSpace(space.asLong())) {
            return;
        }
        List<Mark> here = marks.at(space);
        if (isFilled(level.getBlockState(space))) {
            for (Mark mark : here) {
                Marks.remove(level, mark);
            }
            return;
        }
        boolean removedAny = false;
        for (Mark mark : here) {
            BlockPos support = mark.support();
            if (level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(support.getX()),
                    SectionPos.blockToSectionCoord(support.getZ())) == null) {
                // The supporting block's chunk isn't loaded; look again when it is.
                continue;
            }
            if (!ChalkActions.canSupport(level, support, mark.face())) {
                Marks.remove(level, mark);
                removedAny = true;
            }
        }
        if (!removedAny) {
            // A light the marks placed may have been taken away by something else.
            Marks.reconcileLight(level, space, false);
        }
    }

    /**
     * Whether a block has moved into a mark's space. Air and light blocks leave room; water does too,
     * unless the server says otherwise. Anything else covers the mark, as it would have replaced
     * Chalk's mark block.
     */
    private static boolean isFilled(BlockState state) {
        if (state.isAir() || state.is(Blocks.LIGHT)) {
            return false;
        }
        boolean water = state.is(Blocks.WATER) || state.is(Blocks.BUBBLE_COLUMN);
        return !water || ServerConfig.get().chalkWaterRemovesMarks;
    }
}
