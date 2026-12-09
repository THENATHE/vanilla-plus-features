package com.thenathe.vanillaplus.outposts;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * Kill counts and cleared outposts of one dimension ({@code data/vanilla_plus_features/clearable_outposts.dat} in that
 * dimension's folder), keyed by structure ID and start chunk. Each entry keeps the structure's bounding box, so the
 * spawning check never has to look the structure up.
 */
public final class OutpostData extends SavedData {
    private static final int FORMAT = 1;

    /** One outpost players have fought at. */
    public static final class Outpost {
        private final Identifier structure;
        private final long startChunk;
        private final BoundingBox box;
        private int kills;
        private boolean cleared;

        Outpost(Identifier structure, long startChunk, BoundingBox box, int kills, boolean cleared) {
            this.structure = structure;
            this.startChunk = startChunk;
            this.box = box;
            this.kills = kills;
            this.cleared = cleared;
        }

        public Identifier structure() {
            return structure;
        }

        public ChunkPos start() {
            return ChunkPos.unpack(startChunk);
        }

        public BoundingBox box() {
            return box;
        }

        public int kills() {
            return kills;
        }

        public boolean cleared() {
            return cleared;
        }

        private static final Codec<Outpost> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Identifier.CODEC.fieldOf("structure").forGetter(Outpost::structure),
                Codec.LONG.fieldOf("start").forGetter(outpost -> outpost.startChunk),
                BoundingBox.CODEC.fieldOf("box").forGetter(Outpost::box),
                Codec.INT.optionalFieldOf("kills", 0).forGetter(Outpost::kills),
                Codec.BOOL.optionalFieldOf("cleared", false).forGetter(Outpost::cleared)
        ).apply(instance, Outpost::new));
    }

    private record Key(Identifier structure, long startChunk) {
    }

    private record Saved(int format, List<Outpost> outposts) {
        static final Codec<Saved> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.optionalFieldOf("format", FORMAT).forGetter(Saved::format),
                Outpost.CODEC.listOf().optionalFieldOf("outposts", List.of()).forGetter(Saved::outposts)
        ).apply(instance, Saved::new));
    }

    public static final Codec<OutpostData> CODEC = Saved.CODEC.xmap(OutpostData::new, OutpostData::toSaved);
    public static final SavedDataType<OutpostData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath("vanilla_plus_features", "clearable_outposts"), OutpostData::new, CODEC, null);

    private final Map<Key, Outpost> outposts = new LinkedHashMap<>();
    /** The boxes of cleared outposts, checked on every monster spawn attempt; usually empty or very short. */
    private List<BoundingBox> clearedBoxes = List.of();

    public OutpostData() {
    }

    private OutpostData(Saved saved) {
        for (Outpost outpost : saved.outposts()) {
            outposts.put(new Key(outpost.structure, outpost.startChunk), outpost);
        }
        refreshClearedBoxes();
    }

    private Saved toSaved() {
        return new Saved(FORMAT, new ArrayList<>(outposts.values()));
    }

    public Outpost get(Identifier structure, ChunkPos start, BoundingBox box) {
        return outposts.computeIfAbsent(new Key(structure, start.pack()), key -> new Outpost(structure, key.startChunk(), box, 0, false));
    }

    public Collection<Outpost> all() {
        return outposts.values();
    }

    /** Counts one kill; returns true when this kill clears the outpost. */
    public boolean addKill(Outpost outpost, int killsNeeded) {
        if (outpost.cleared) {
            return false;
        }
        outpost.kills++;
        if (outpost.kills >= killsNeeded) {
            outpost.cleared = true;
            refreshClearedBoxes();
        }
        setDirty();
        return outpost.cleared;
    }

    public void setCleared(Outpost outpost, boolean cleared) {
        outpost.cleared = cleared;
        if (!cleared) {
            outpost.kills = 0;
        }
        refreshClearedBoxes();
        setDirty();
    }

    /** Whether {@code pos} lies in a cleared outpost: the whole area the outpost's own spawns cover. */
    public boolean inClearedOutpost(BlockPos pos) {
        for (BoundingBox box : clearedBoxes) {
            if (box.isInside(pos)) {
                return true;
            }
        }
        return false;
    }

    private void refreshClearedBoxes() {
        clearedBoxes = outposts.values().stream().filter(Outpost::cleared).map(Outpost::box).toList();
    }
}
