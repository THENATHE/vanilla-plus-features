package com.thenathe.vanillaplus.mobs;

import com.thenathe.vanillaplus.config.ServerConfig;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSpawnOverride;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import it.unimi.dsi.fastutil.longs.LongSet;
import org.apache.commons.lang3.mutable.MutableBoolean;

/**
 * Where a newly spawned mob came from, as far as the harder-mobs settings care. Natural spawning always counts; the
 * others each have a setting, off by default. Anything else (commands, conversions, reinforcements, jockeys, mobs
 * summoned by other mobs) is never changed.
 */
enum SpawnSource {
    NATURAL,
    SPAWNER,
    SPAWN_EGG,
    RAID,
    STRUCTURE;

    /** The source for a spawn reason, or null for reasons the features leave alone. */
    static SpawnSource of(EntitySpawnReason reason) {
        return switch (reason) {
            case NATURAL, CHUNK_GENERATION -> NATURAL;
            case SPAWNER, TRIAL_SPAWNER -> SPAWNER;
            case SPAWN_ITEM_USE, DISPENSER -> SPAWN_EGG;
            case EVENT, PATROL -> RAID;
            case STRUCTURE -> STRUCTURE;
            default -> null;
        };
    }

    boolean allowed(ServerConfig config) {
        return switch (this) {
            case NATURAL -> true;
            case SPAWNER -> config.harderMobsFromSpawners;
            case SPAWN_EGG -> config.harderMobsFromSpawnEggs;
            case RAID -> config.harderMobsInRaids;
            case STRUCTURE -> config.harderMobsInStructures;
        };
    }

    /**
     * Natural spawns inside a structure that brings its own mobs (a fortress, an outpost, a monument, a witch hut)
     * belong to the structure, exactly where vanilla's spawner would have picked from the structure's list.
     */
    static boolean structureOwnsSpawn(ServerLevel level, BlockPos pos, MobCategory category) {
        StructureManager structures = level.structureManager();
        if (NaturalSpawner.isInNetherFortressBounds(pos, level, category, structures)) {
            return true;
        }
        for (Map.Entry<Structure, LongSet> entry : structures.getAllStructuresAt(pos).entrySet()) {
            StructureSpawnOverride override = entry.getKey().spawnOverrides().get(category);
            if (override == null) {
                continue;
            }
            Predicate<StructureStart> contains = override.boundingBox() == StructureSpawnOverride.BoundingBoxType.PIECE
                    ? start -> structures.structureHasPieceAt(pos, start)
                    : start -> start.getBoundingBox().isInside(pos);
            MutableBoolean inside = new MutableBoolean(false);
            structures.fillStartsForStructure(entry.getKey(), entry.getValue(), start -> {
                if (inside.isFalse() && contains.test(start)) {
                    inside.setTrue();
                }
            });
            if (inside.isTrue()) {
                return true;
            }
        }
        return false;
    }
}
