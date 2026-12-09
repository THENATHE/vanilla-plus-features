package com.thenathe.vanillaplus.petcare;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Every pet that died leaving a collar and hasn't come back yet, in the overworld's saved data
 * ({@code data/vanilla_plus_features/pet_collars.dat}). Records stay there until a collar brings the pet back, with
 * the feature switched off as well, so no pet is ever lost by switching it off and on again.
 */
public final class FallenPets extends SavedData {
    private static final Logger LOGGER = LoggerFactory.getLogger("vanilla_plus_features");
    private static final int FORMAT = 1;

    /** Records stay raw NBT until read one by one, so one damaged entry can't lose the others. */
    private record Saved(int format, int nextId, List<CompoundTag> pets) {
        static final Codec<Saved> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.optionalFieldOf("format", FORMAT).forGetter(Saved::format),
                Codec.INT.optionalFieldOf("next_id", 1).forGetter(Saved::nextId),
                CompoundTag.CODEC.listOf().optionalFieldOf("pets", List.of()).forGetter(Saved::pets)
        ).apply(instance, Saved::new));
    }

    public static final Codec<FallenPets> CODEC = Saved.CODEC.xmap(FallenPets::new, FallenPets::toSaved);
    public static final SavedDataType<FallenPets> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath("vanilla_plus_features", "pet_collars"), FallenPets::new, CODEC, null);

    private final Map<Integer, FallenPet> byId = new LinkedHashMap<>();
    /** The record of each pet by the pet's UUID, so a death can find an earlier record without a search. */
    private final Map<UUID, Integer> byPet = new HashMap<>();
    /** Entries that couldn't be read. They are logged once and saved back exactly as they were. */
    private final List<CompoundTag> unreadable = new ArrayList<>();
    private int nextId = 1;

    public FallenPets() {
    }

    private FallenPets(Saved saved) {
        nextId = Math.max(1, saved.nextId());
        for (CompoundTag entry : saved.pets()) {
            var read = FallenPet.CODEC.parse(NbtOps.INSTANCE, entry);
            if (read.result().isPresent()) {
                FallenPet pet = read.result().get();
                byId.put(pet.id(), pet);
                byPet.put(pet.pet(), pet.id());
                nextId = Math.max(nextId, pet.id() + 1);
            } else {
                unreadable.add(entry);
                LOGGER.error("A pet waiting for its collar couldn't be read and is kept as it was: {} ({})", entry,
                        read.error().map(error -> error.message()).orElse("unknown error"));
            }
        }
        setDirty(false);
    }

    private Saved toSaved() {
        List<CompoundTag> pets = new ArrayList<>(unreadable);
        for (FallenPet pet : byId.values()) {
            pets.add((CompoundTag) FallenPet.CODEC.encodeStart(NbtOps.INSTANCE, pet).getOrThrow());
        }
        return new Saved(FORMAT, nextId, pets);
    }

    public static FallenPets get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public int takeNextId() {
        setDirty();
        return nextId++;
    }

    public @Nullable FallenPet get(int id) {
        return byId.get(id);
    }

    public Collection<FallenPet> all() {
        return List.copyOf(byId.values());
    }

    public List<FallenPet> ownedBy(UUID owner) {
        List<FallenPet> owned = new ArrayList<>();
        for (FallenPet pet : byId.values()) {
            if (pet.owner().equals(owner)) {
                owned.add(pet);
            }
        }
        return owned;
    }

    public @Nullable FallenPet forPet(UUID pet) {
        Integer id = byPet.get(pet);
        return id == null ? null : byId.get(id);
    }

    public void put(FallenPet pet) {
        byId.put(pet.id(), pet);
        byPet.put(pet.pet(), pet.id());
        setDirty();
    }

    /**
     * Keeps a pet that just died and returns its record, numbered. A pet that is still waiting can only die again by
     * some trick that copied it; it then keeps its number, the newer death replaces the older one, and the older
     * collar stops working as a replaced one does, so one pet never has two collars that work.
     */
    public FallenPet recordDeath(FallenPet died) {
        FallenPet earlier = forPet(died.pet());
        FallenPet recorded = earlier == null ? died.numbered(takeNextId(), 1) : died.numbered(earlier.id(), earlier.copy() + 1);
        put(recorded);
        return recorded;
    }

    /** Removes the record and says whether it was still there, so two collars can never both bring the pet back. */
    public boolean remove(FallenPet pet) {
        if (byId.remove(pet.id()) == null) {
            return false;
        }
        byPet.remove(pet.pet(), pet.id());
        setDirty();
        return true;
    }
}
