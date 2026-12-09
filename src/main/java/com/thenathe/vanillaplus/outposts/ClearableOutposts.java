package com.thenathe.vanillaplus.outposts;

import com.thenathe.vanillaplus.config.ServerConfig;
import com.thenathe.vanillaplus.mixin.outposts.PatrollingMonsterAccessor;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.monster.PatrollingMonster;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSpawnOverride;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/**
 * Pillager outposts stop spawning pillagers once players have killed enough of them nearby.
 *
 * <p>An outpost spawns its pillagers through vanilla's structure spawn override: inside the outpost's whole bounding
 * box, monster spawns use the outpost's own list instead of the biome's. A cleared outpost's box gets an empty list
 * instead, so nothing spawns there naturally at all, and the area simply goes quiet. Patrols, raids and pillagers
 * already alive are not touched.
 */
public final class ClearableOutposts {
    private ClearableOutposts() {
    }

    public static void initialize() {
        ServerLivingEntityEvents.AFTER_DEATH.register(ClearableOutposts::afterDeath);
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> OutpostCommands.register(dispatcher));
    }

    public static OutpostData data(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(OutpostData.TYPE);
    }

    /** Whether natural monster spawning at {@code pos} is switched off because an outpost there was cleared. */
    public static boolean silenced(ServerLevel level, MobCategory category, BlockPos pos) {
        return category == MobCategory.MONSTER && ServerConfig.get().clearableOutposts && data(level).inClearedOutpost(pos);
    }

    private static void afterDeath(LivingEntity entity, DamageSource source) {
        ServerConfig config = ServerConfig.get();
        if (!config.clearableOutposts || !(entity.level() instanceof ServerLevel level) || !countsAsOutpostMob(entity)) {
            return;
        }
        ServerPlayer killer = entity.getLastHurtByPlayer() instanceof ServerPlayer player ? player : null;
        if (config.outpostPlayerKillsOnly && killer == null) {
            return;
        }
        for (StructureStart start : outpostsNear(level, entity.blockPosition(), config.outpostRadius)) {
            if (spawnsHere(start.getStructure(), entity)) {
                countKill(level, start, killer, config);
            }
        }
    }

    /** Raiders in a raid or on patrol are just passing by; only an outpost's own pillagers count. */
    private static boolean countsAsOutpostMob(LivingEntity entity) {
        if (entity instanceof Raider raider && raider.hasActiveRaid()) {
            return false;
        }
        return !(entity instanceof PatrollingMonster patroller && ((PatrollingMonsterAccessor) patroller).vanillaPlus$isPatrolling());
    }

    /** Whether {@code entity}'s kind is one the structure spawns itself. */
    private static boolean spawnsHere(Structure structure, LivingEntity entity) {
        for (StructureSpawnOverride override : structure.spawnOverrides().values()) {
            for (var weighted : override.spawns().unwrap()) {
                MobSpawnSettings.SpawnerData spawner = weighted.value();
                if (spawner.type() == entity.getType()) {
                    return true;
                }
            }
        }
        return false;
    }

    private static void countKill(ServerLevel level, StructureStart start, ServerPlayer killer, ServerConfig config) {
        OutpostData data = data(level);
        OutpostData.Outpost outpost = data.get(structureId(level, start.getStructure()), start.getChunkPos(), start.getBoundingBox());
        if (outpost.cleared()) {
            return;
        }
        boolean clearedNow = data.addKill(outpost, config.outpostKillsNeeded);
        if (!config.outpostMessages) {
            return;
        }
        for (ServerPlayer player : playersAround(level, outpost.box(), config.outpostRadius, killer)) {
            if (clearedNow) {
                player.sendSystemMessage(Component.translatableWithFallback("vanilla_plus_features.outposts.cleared",
                        "This outpost is cleared. No more pillagers will gather here."));
                player.connection.send(new ClientboundSoundPacket(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS,
                        player.getX(), player.getY(), player.getZ(), 1.0F, 1.0F, level.getRandom().nextLong()));
            } else {
                player.sendOverlayMessage(Component.translatableWithFallback("vanilla_plus_features.outposts.progress",
                        "Outpost: %s of %s pillagers defeated", outpost.kills(), config.outpostKillsNeeded));
            }
        }
    }

    private static List<ServerPlayer> playersAround(ServerLevel level, BoundingBox box, int radius, ServerPlayer killer) {
        List<ServerPlayer> players = new ArrayList<>();
        for (ServerPlayer player : level.players()) {
            if (player == killer || horizontalDistance(box, player.blockPosition()) <= radius) {
                players.add(player);
            }
        }
        return players;
    }

    /**
     * The pillager outposts within {@code radius} blocks of {@code pos}, measured to the edge of each outpost's box.
     * Only loaded chunks are read: each chunk an outpost's box overlaps carries a reference to it.
     */
    public static List<StructureStart> outpostsNear(ServerLevel level, BlockPos pos, int radius) {
        Structure outpost = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(BuiltinStructures.PILLAGER_OUTPOST);
        if (outpost == null) {
            return List.of();
        }
        LongSet starts = new LongOpenHashSet();
        int minChunkX = (pos.getX() - radius) >> 4;
        int maxChunkX = (pos.getX() + radius) >> 4;
        int minChunkZ = (pos.getZ() - radius) >> 4;
        int maxChunkZ = (pos.getZ() + radius) >> 4;
        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
                if (chunk != null) {
                    starts.addAll(chunk.getReferencesForStructure(outpost));
                }
            }
        }
        List<StructureStart> found = new ArrayList<>();
        for (long key : starts) {
            ChunkPos startChunk = ChunkPos.unpack(key);
            LevelChunk chunk = level.getChunkSource().getChunkNow(startChunk.x(), startChunk.z());
            StructureStart start = chunk == null ? null : chunk.getStartForStructure(outpost);
            if (start != null && !start.getPieces().isEmpty() && horizontalDistance(start.getBoundingBox(), pos) <= radius) {
                found.add(start);
            }
        }
        return found;
    }

    /** Horizontal distance from {@code pos} to the nearest point of {@code box}; 0 inside it. */
    static double horizontalDistance(BoundingBox box, BlockPos pos) {
        int dx = Math.max(0, Math.max(box.minX() - pos.getX(), pos.getX() - box.maxX()));
        int dz = Math.max(0, Math.max(box.minZ() - pos.getZ(), pos.getZ() - box.maxZ()));
        return Math.sqrt((double) dx * dx + (double) dz * dz);
    }

    static Identifier structureId(ServerLevel level, Structure structure) {
        return level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getKey(structure);
    }
}
