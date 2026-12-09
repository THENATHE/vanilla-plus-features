package com.thenathe.vanillaplus.graves;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Every grave on the server, keyed by dimension and position, and the players who chose to have no graves. Kept in
 * the overworld's saved data ({@code data/vanilla_plus_features/graves.dat}), never in the grave blocks.
 */
public final class GraveData extends SavedData {
    private static final Logger LOGGER = LoggerFactory.getLogger("vanilla_plus_features");
    private static final int FORMAT = 1;

    /** Graves stay raw NBT until read one by one, so one damaged entry can't lose the others. */
    private record Saved(int format, int nextId, List<CompoundTag> graves, List<UUID> optedOut) {
        static final Codec<Saved> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.optionalFieldOf("format", FORMAT).forGetter(Saved::format),
                Codec.INT.optionalFieldOf("next_id", 1).forGetter(Saved::nextId),
                CompoundTag.CODEC.listOf().optionalFieldOf("graves", List.of()).forGetter(Saved::graves),
                UUIDUtil.CODEC.listOf().optionalFieldOf("opted_out", List.of()).forGetter(Saved::optedOut)
        ).apply(instance, Saved::new));
    }

    public static final Codec<GraveData> CODEC = Saved.CODEC.xmap(GraveData::new, GraveData::toSaved);
    public static final SavedDataType<GraveData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath("vanilla_plus_features", "graves"), GraveData::new, CODEC, null);

    private final Map<Integer, Grave> byId = new LinkedHashMap<>();
    private final Map<Identifier, Long2ObjectOpenHashMap<Grave>> byPosition = new HashMap<>();
    private final Set<UUID> optedOut = new HashSet<>();
    /** Entries that couldn't be read. They are logged once and saved back exactly as they were. */
    private final List<CompoundTag> unreadable = new ArrayList<>();
    private int nextId = 1;

    public GraveData() {
    }

    private GraveData(Saved saved) {
        nextId = Math.max(1, saved.nextId());
        for (CompoundTag entry : saved.graves()) {
            var read = Grave.CODEC.parse(NbtOps.INSTANCE, entry);
            if (read.result().isPresent()) {
                Grave grave = read.result().get();
                put(grave);
                nextId = Math.max(nextId, grave.id() + 1);
            } else {
                unreadable.add(entry);
                LOGGER.error("A saved grave couldn't be read and is kept as it was: {} ({})", entry,
                        read.error().map(error -> error.message()).orElse("unknown error"));
            }
        }
        optedOut.addAll(saved.optedOut());
        setDirty(false);
    }

    private Saved toSaved() {
        List<CompoundTag> graves = new ArrayList<>(unreadable);
        for (Grave grave : byId.values()) {
            graves.add((CompoundTag) Grave.CODEC.encodeStart(NbtOps.INSTANCE, grave).getOrThrow());
        }
        return new Saved(FORMAT, nextId, graves, List.copyOf(optedOut));
    }

    public static GraveData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public int takeNextId() {
        setDirty();
        return nextId++;
    }

    public boolean isEmpty() {
        return byId.isEmpty();
    }

    public Grave at(Identifier dimension, BlockPos pos) {
        Long2ObjectOpenHashMap<Grave> graves = byPosition.get(dimension);
        return graves == null ? null : graves.get(pos.asLong());
    }

    public Grave byId(int id) {
        return byId.get(id);
    }

    public Collection<Grave> all() {
        return List.copyOf(byId.values());
    }

    public List<Grave> ownedBy(UUID owner) {
        List<Grave> owned = new ArrayList<>();
        for (Grave grave : byId.values()) {
            if (grave.owner().equals(owner)) {
                owned.add(grave);
            }
        }
        return owned;
    }

    /** The grave made last of those {@code owner} still has. */
    public Optional<Grave> newestOf(UUID owner) {
        return ownedBy(owner).stream().max(Comparator.comparingInt(Grave::id));
    }

    public void put(Grave grave) {
        Grave replaced = byId.put(grave.id(), grave);
        if (replaced != null && !replaced.pos().equals(grave.pos())) {
            byPosition.get(replaced.dimension()).remove(replaced.pos().asLong());
        }
        byPosition.computeIfAbsent(grave.dimension(), dimension -> new Long2ObjectOpenHashMap<>()).put(grave.pos().asLong(), grave);
        setDirty();
    }

    /** Removes the grave and says whether it was still there, so two callers can never both take its contents. */
    public boolean remove(Grave grave) {
        Grave removed = byId.remove(grave.id());
        if (removed == null) {
            return false;
        }
        Long2ObjectOpenHashMap<Grave> graves = byPosition.get(removed.dimension());
        if (graves != null) {
            graves.remove(removed.pos().asLong());
        }
        setDirty();
        return true;
    }

    public boolean optedOut(UUID player) {
        return optedOut.contains(player);
    }

    public void setOptedOut(UUID player, boolean noGraves) {
        boolean changed = noGraves ? optedOut.add(player) : optedOut.remove(player);
        if (changed) {
            setDirty();
        }
    }
}
