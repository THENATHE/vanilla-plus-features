package com.thenathe.vanillaplus.trees;

import com.mojang.serialization.Codec;
import com.thenathe.vanillaplus.VanillaPlusFeatures;
import com.thenathe.vanillaplus.config.ServerConfig;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.Arrays;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * Remembers which logs players placed, so tree felling never takes a build apart. Each chunk keeps the positions of
 * the logs placed in it, saved with the chunk. Only chunks where a player placed a log while tree felling was on get
 * the record at all.
 *
 * <p>The set stored on a chunk is never changed in place: every change stores a new one, so a chunk being saved on
 * another thread always sees a whole set.
 */
public final class PlacedLogs {
    private static final Codec<LongSet> POSITIONS_CODEC = Codec.LONG_STREAM.xmap(
            stream -> new LongOpenHashSet(stream.toArray()),
            positions -> Arrays.stream(positions.toLongArray()));

    public static final AttachmentType<LongSet> PLACED_LOGS = AttachmentRegistry.create(
            Identifier.fromNamespaceAndPath(VanillaPlusFeatures.MOD_ID, "placed_logs"),
            builder -> builder.persistent(POSITIONS_CODEC));

    private PlacedLogs() {
    }

    /** Called once at start-up so the attachment is registered before any chunk loads. */
    public static void initialize() {
    }

    /** Runs after a player places a block from an item. */
    public static void placed(ServerLevel level, BlockPos pos, BlockState state) {
        ServerConfig config = ServerConfig.get();
        if (!config.treeFelling || !config.treeFellingTrackPlacedLogs) {
            return;
        }
        if (state.is(BlockTags.LOGS)) {
            change(level, pos, true);
        } else {
            // A sapling planted where a placed log once stood: the tree that grows there is natural.
            change(level, pos, false);
        }
    }

    /** Runs after a player breaks a block. */
    public static void broken(ServerLevel level, BlockPos pos) {
        change(level, pos, false);
    }

    public static boolean isPlaced(ServerLevel level, BlockPos pos) {
        LongSet positions = level.getChunkAt(pos).getAttached(PLACED_LOGS);
        return positions != null && positions.contains(pos.asLong());
    }

    private static void change(ServerLevel level, BlockPos pos, boolean placed) {
        LevelChunk chunk = level.getChunkAt(pos);
        LongSet positions = chunk.getAttached(PLACED_LOGS);
        long key = pos.asLong();
        if (placed == (positions != null && positions.contains(key))) {
            return;
        }
        LongSet updated = positions == null ? new LongOpenHashSet() : new LongOpenHashSet(positions);
        if (placed) {
            updated.add(key);
        } else {
            updated.remove(key);
        }
        if (updated.isEmpty()) {
            chunk.removeAttached(PLACED_LOGS);
        } else {
            chunk.setAttached(PLACED_LOGS, updated);
        }
        chunk.markUnsaved();
    }
}
