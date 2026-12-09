package com.thenathe.vanillaplus.catchup;

import com.thenathe.vanillaplus.catchup.kind.BlockEntityKind;
import com.thenathe.vanillaplus.catchup.kind.BlockKind;
import com.thenathe.vanillaplus.catchup.kind.Kinds;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.gamerules.GameRules;

/**
 * Catching up one chunk, a little at a time. It first finds the blocks to grow, a section per step, without
 * changing anything; then it takes the chunk's owed time and grows them a block per step, then runs its furnaces,
 * each in as many steps as the budget needs. Between steps the budget is checked, so a chunk full of farms is
 * spread over as many ticks as it needs.
 *
 * <p>If the chunk stops ticking before the job takes its time, the time stays owed on the chunk for later. If it
 * stops ticking part way through growing, the rest of that time is dropped rather than risk growing anything twice.
 */
final class ChunkJob {
    private static final int SECTION_SIZE = 16;
    private static final long NOT_STARTED = -1;

    private final ServerLevel level;
    private final ChunkPos pos;
    private final LongArrayList blocks = new LongArrayList();
    private int nextSection;
    private int nextBlock;
    private List<BlockPos> blockEntities;
    private int nextBlockEntity;
    /** The ticks the current block entity still has to run, when it was broken off part-way. */
    private long blockEntityTicksLeft = NOT_STARTED;
    private Window window;

    ChunkJob(ServerLevel level, ChunkPos pos) {
        this.level = level;
        this.pos = pos;
    }

    /** Works until done or the budget is spent; returns true when there is nothing more to do. */
    boolean run(Kinds kinds, Budget budget) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(pos.x(), pos.z());
        ChunkStamp stamp = chunk == null ? null : chunk.getAttached(ChunkStamp.TYPE);
        if (stamp == null) {
            return true;
        }
        if (!level.shouldTickBlocksAt(pos.pack())) {
            // Queued again when it next ticks.
            stamp.setQueued(false);
            return true;
        }
        boolean finished = work(chunk, stamp, kinds, budget);
        if (finished) {
            stamp.setQueued(false);
        }
        return finished;
    }

    private boolean work(LevelChunk chunk, ChunkStamp stamp, Kinds kinds, Budget budget) {
        if (window == null) {
            int sections = kinds.hasBlocks() ? chunk.getSections().length : 0;
            while (nextSection < sections) {
                if (budget.isSpent()) {
                    return false;
                }
                findBlocks(chunk, nextSection++, kinds);
            }
            long elapsed = stamp.takeOwed();
            if (elapsed <= 0) {
                return true;
            }
            int randomTickSpeed = level.getGameRules().get(GameRules.RANDOM_TICK_SPEED);
            window = new Window(level, elapsed, randomTickSpeed, level.getRandom());
        }
        while (nextBlock < blocks.size()) {
            if (budget.isSpent()) {
                return false;
            }
            BlockPos at = BlockPos.of(blocks.getLong(nextBlock));
            BlockState state = level.getBlockState(at);
            BlockKind kind = kinds.forBlock(state.getBlock());
            boolean heavy = kind != null && kind.isHeavy(state);
            if (heavy && !budget.allowsHeavyStep()) {
                return false;
            }
            nextBlock++;
            if (kind != null) {
                long start = System.nanoTime();
                kind.catchUp(window, at, state);
                CatchUp.stats.stepTook(System.nanoTime() - start, state.getBlock());
                if (heavy) {
                    budget.tookHeavyStep();
                }
            }
        }
        if (blockEntities == null) {
            blockEntities = new ArrayList<>();
            if (kinds.hasBlockEntities()) {
                for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
                    if (kinds.forBlockEntity(blockEntity) != null) {
                        blockEntities.add(blockEntity.getBlockPos());
                    }
                }
            }
        }
        while (nextBlockEntity < blockEntities.size()) {
            if (budget.isSpent()) {
                return false;
            }
            BlockEntity blockEntity = chunk.getBlockEntity(blockEntities.get(nextBlockEntity));
            BlockEntityKind kind = blockEntity == null ? null : kinds.forBlockEntity(blockEntity);
            long ticksLeft = 0;
            if (kind != null && !blockEntity.isRemoved()) {
                long ticks = blockEntityTicksLeft == NOT_STARTED ? window.elapsed() : blockEntityTicksLeft;
                long start = System.nanoTime();
                ticksLeft = kind.catchUp(window, blockEntity, ticks, budget::isSpent);
                CatchUp.stats.stepTook(System.nanoTime() - start, blockEntity.getBlockState().getBlock());
            }
            if (ticksLeft > 0) {
                // Carried on next tick from where it was left; the block entity holds everything else.
                blockEntityTicksLeft = ticksLeft;
                return false;
            }
            blockEntityTicksLeft = NOT_STARTED;
            nextBlockEntity++;
        }
        return true;
    }

    private void findBlocks(LevelChunk chunk, int sectionIndex, Kinds kinds) {
        LevelChunkSection section = chunk.getSection(sectionIndex);
        if (section.hasOnlyAir() || !section.isRandomlyTicking() || !section.getStates().maybeHas(kinds::covers)) {
            return;
        }
        int baseX = pos.getMinBlockX();
        int baseY = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(sectionIndex));
        int baseZ = pos.getMinBlockZ();
        for (int y = 0; y < SECTION_SIZE; y++) {
            for (int z = 0; z < SECTION_SIZE; z++) {
                for (int x = 0; x < SECTION_SIZE; x++) {
                    BlockState state = section.getBlockState(x, y, z);
                    if (state.isRandomlyTicking() && kinds.covers(state)) {
                        blocks.add(BlockPos.asLong(baseX + x, baseY + y, baseZ + z));
                    }
                }
            }
        }
    }
}
