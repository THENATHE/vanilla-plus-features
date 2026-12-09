package com.thenathe.vanillaplus.chalk.mark;

import com.mojang.serialization.Codec;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The marks stored in one chunk, kept as a chunk data attachment. Instances never change; edits
 * return a new one, which is set back on the chunk so it gets saved.
 */
public final class ChunkMarks {
    public static final Codec<ChunkMarks> CODEC = Mark.CODEC.listOf().xmap(ChunkMarks::new, ChunkMarks::all);

    private final List<Mark> marks;
    private final Long2ObjectMap<List<Mark>> bySpace = new Long2ObjectOpenHashMap<>();

    public ChunkMarks(List<Mark> marks) {
        List<Mark> unique = new ArrayList<>(marks.size());
        for (Mark mark : marks) {
            // A later entry for the same face wins, so merging old and new data can't duplicate a mark.
            unique.removeIf(existing -> existing.space().equals(mark.space()) && existing.face() == mark.face());
            unique.add(mark);
        }
        this.marks = List.copyOf(unique);
        for (Mark mark : this.marks) {
            bySpace.computeIfAbsent(mark.space().asLong(), key -> new ArrayList<>(1)).add(mark);
        }
    }

    public List<Mark> all() {
        return marks;
    }

    public boolean isEmpty() {
        return marks.isEmpty();
    }

    public boolean hasSpace(long packedPos) {
        return bySpace.containsKey(packedPos);
    }

    public List<Mark> at(BlockPos space) {
        return bySpace.getOrDefault(space.asLong(), List.of());
    }

    public Optional<Mark> get(BlockPos space, Direction face) {
        for (Mark mark : at(space)) {
            if (mark.face() == face) {
                return Optional.of(mark);
            }
        }
        return Optional.empty();
    }

    /** Adds a mark, replacing whatever was drawn on the same face. */
    public ChunkMarks with(Mark mark) {
        List<Mark> updated = new ArrayList<>(marks);
        updated.add(mark);
        return new ChunkMarks(updated);
    }

    public ChunkMarks without(Mark mark) {
        List<Mark> updated = new ArrayList<>(marks);
        updated.removeIf(existing -> existing.space().equals(mark.space()) && existing.face() == mark.face());
        return new ChunkMarks(updated);
    }
}
