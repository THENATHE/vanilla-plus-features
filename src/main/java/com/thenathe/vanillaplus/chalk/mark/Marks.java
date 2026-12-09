package com.thenathe.vanillaplus.chalk.mark;

import com.thenathe.vanillaplus.chalk.Chalk;
import com.thenathe.vanillaplus.config.ServerConfig;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Reading and changing the marks in a level. Every change goes through here so the stored data,
 * the light blocks and what players see stay in step.
 */
public final class Marks {
    public static final AttachmentType<ChunkMarks> ATTACHMENT =
            AttachmentRegistry.create(Chalk.id("marks"), builder -> builder.persistent(ChunkMarks.CODEC));

    private Marks() {
    }

    public static void initialize() {
        // Registers the attachment type when the class loads.
    }

    /** The marks of a chunk that's loaded, or null when it has none or isn't loaded. */
    public static ChunkMarks inChunk(ServerLevel level, int chunkX, int chunkZ) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
        return chunk == null ? null : chunk.getAttached(ATTACHMENT);
    }

    public static ChunkMarks containing(ServerLevel level, BlockPos pos) {
        return inChunk(level, SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()));
    }

    public static List<Mark> at(ServerLevel level, BlockPos space) {
        ChunkMarks marks = containing(level, space);
        return marks == null ? List.of() : marks.at(space);
    }

    public static Optional<Mark> find(ServerLevel level, BlockPos space, Direction face) {
        ChunkMarks marks = containing(level, space);
        return marks == null ? Optional.empty() : marks.get(space, face);
    }

    /** Draws a mark, replacing any mark already on that face. */
    public static void put(ServerLevel level, Mark mark) {
        LevelChunk chunk = level.getChunkAt(mark.space());
        ChunkMarks before = chunk.getAttached(ATTACHMENT);
        Optional<Mark> replaced = before == null ? Optional.empty() : before.get(mark.space(), mark.face());
        // A replacement keeps owning the light it already placed until the light is reconsidered below.
        Mark stored = replaced.filter(Mark::lit).isPresent() ? mark.withLit(true) : mark;
        replaced.ifPresent(old -> MarkDisplays.hide(level, old));
        store(chunk, (before == null ? new ChunkMarks(List.of()) : before).with(stored));
        MarkDisplays.show(level, stored);
        reconcileLight(level, mark.space(), false);
    }

    public static void remove(ServerLevel level, Mark mark) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(
                SectionPos.blockToSectionCoord(mark.space().getX()), SectionPos.blockToSectionCoord(mark.space().getZ()));
        if (chunk == null) {
            return;
        }
        ChunkMarks before = chunk.getAttached(ATTACHMENT);
        // The stored copy is the one that knows whether the mark owns a light.
        Mark stored = before == null ? null : before.get(mark.space(), mark.face()).orElse(null);
        if (stored == null) {
            return;
        }
        store(chunk, before.without(stored));
        MarkDisplays.hide(level, stored);
        reconcileLight(level, stored.space(), stored.lit());
    }

    private static void store(LevelChunk chunk, ChunkMarks marks) {
        if (marks.isEmpty()) {
            chunk.removeAttached(ATTACHMENT);
        } else {
            chunk.setAttached(ATTACHMENT, marks);
        }
    }

    /**
     * Makes the light in a mark's space agree with the marks in it: a glow mark gets a light block if
     * the space is empty air and lights are on, and a light a mark placed goes once no glow mark is
     * left. Lights the marks didn't place, and any other block, are never touched.
     *
     * @param inheritedLight a mark that owned this space's light has just been removed
     */
    static void reconcileLight(ServerLevel level, BlockPos space, boolean inheritedLight) {
        LevelChunk chunk = level.getChunkAt(space);
        ChunkMarks marks = chunk.getAttached(ATTACHMENT);
        List<Mark> here = marks == null ? List.of() : marks.at(space);
        BlockState state = level.getBlockState(space);
        boolean ownsLight = inheritedLight || here.stream().anyMatch(Mark::lit);
        Optional<Mark> glowing = here.stream().filter(mark -> mark.variant().glow()).findFirst();

        if (ownsLight && !state.is(Blocks.LIGHT)) {
            // Someone else removed or replaced the light; the marks no longer own anything here.
            setLit(chunk, here, null);
            return;
        }
        if (ownsLight && glowing.isEmpty()) {
            setLit(chunk, here, null);
            boolean waterlogged = state.getValue(BlockStateProperties.WATERLOGGED);
            level.setBlock(space, waterlogged ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            return;
        }
        if (ownsLight) {
            // Keep the light, but make sure a glowing mark is the one holding it.
            setLit(chunk, here, glowing.get());
            return;
        }
        ServerConfig config = ServerConfig.get();
        if (glowing.isPresent() && config.chalkGlowLight && state.isAir()) {
            BlockState light = Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, config.chalkGlowLightLevel);
            if (level.setBlock(space, light, Block.UPDATE_ALL)) {
                setLit(chunk, here, glowing.get());
            }
        }
    }

    /** Marks {@code owner} as the one holding the light in its space, or nobody when it's null. */
    private static void setLit(LevelChunk chunk, List<Mark> here, Mark owner) {
        ChunkMarks marks = chunk.getAttached(ATTACHMENT);
        if (marks == null) {
            return;
        }
        List<Mark> changed = new ArrayList<>();
        for (Mark mark : here) {
            boolean shouldOwn = owner != null && mark.face() == owner.face();
            if (mark.lit() != shouldOwn) {
                changed.add(mark.withLit(shouldOwn));
            }
        }
        if (changed.isEmpty()) {
            return;
        }
        for (Mark mark : changed) {
            marks = marks.with(mark);
        }
        store(chunk, marks);
    }

    /**
     * Whether a block change at {@code pos} could affect a mark: true when a mark lives in that block
     * or in one of the six next to it. Called for every block change, so it avoids looking outside
     * the chunk unless the block is on the chunk's edge.
     */
    public static boolean nearAnyMark(ServerLevel level, LevelChunk chunk, BlockPos pos) {
        ChunkMarks own = chunk.getAttached(ATTACHMENT);
        int localX = pos.getX() & 15;
        int localZ = pos.getZ() & 15;
        boolean onEdge = localX == 0 || localX == 15 || localZ == 0 || localZ == 15;
        if (own == null && !onEdge) {
            return false;
        }
        if (own != null && own.hasSpace(pos.asLong())) {
            return true;
        }
        BlockPos.MutableBlockPos neighbour = new BlockPos.MutableBlockPos();
        for (Direction direction : Direction.values()) {
            neighbour.setWithOffset(pos, direction);
            boolean sameChunk = (neighbour.getX() >> 4) == (pos.getX() >> 4) && (neighbour.getZ() >> 4) == (pos.getZ() >> 4);
            ChunkMarks marks = sameChunk ? own : containing(level, neighbour);
            if (marks != null && marks.hasSpace(neighbour.asLong())) {
                return true;
            }
        }
        return false;
    }
}
