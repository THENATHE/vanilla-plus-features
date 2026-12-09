package com.thenathe.vanillaplus.mobs;

import com.thenathe.vanillaplus.config.ServerConfig;
import com.thenathe.vanillaplus.mixin.SpawnStateInvoker;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Packs with a leader: now and then a natural spawn becomes an elite leader with a few followers of its own kind.
 * While the leader lives it strengthens followers near it; when it dies they are left weakened and lose their target.
 *
 * <p>Followers only spawn where vanilla's own mob caps still have room, and each one is counted against them like
 * any other spawn. The leader's aura is the only thing the harder-mobs features do after spawning: once a second,
 * each loaded leader looks for its followers in a small box around it.
 */
final class MobPacks {
    static final String LEADER_TAG = "vanilla_plus_features.pack_leader";
    static final String FOLLOWER_TAG = "vanilla_plus_features.pack_member";
    /** A follower also carries its leader's UUID, so two packs side by side don't strengthen each other. */
    static final String PACK_TAG_PREFIX = "vanilla_plus_features.pack.";
    /** How far from the leader followers may spawn, in blocks. */
    static final int SPREAD = 4;
    static final int PLACEMENT_TRIES = 8;
    /** Vanilla never spawns a mob this close to a player (24 blocks) or to the world spawn. */
    static final double MIN_PLAYER_DISTANCE = 24;
    static final int AURA_INTERVAL_TICKS = 20;
    /** The aura's effects last a little longer than the interval, so they never flicker off between refreshes. */
    static final int AURA_DURATION_TICKS = 60;
    static final double AURA_RADIUS = 16;
    /** Followers this close to a dying leader lose heart. */
    static final double LEADERLESS_RADIUS = 32;
    static final int LEADERLESS_WEAKNESS_TICKS = 20 * 30;
    static final int LEADERLESS_SLOWNESS_TICKS = 20 * 10;

    /** Leaders in loaded chunks. Weak keys, so a leader that leaves without an unload event can't be held on to. */
    private static final Set<Mob> LOADED_LEADERS = Collections.newSetFromMap(new WeakHashMap<>());
    private static long auraNanos;
    private static long auraRuns;

    private MobPacks() {
    }

    static String packTag(Entity leader) {
        return PACK_TAG_PREFIX + leader.getUUID();
    }

    static void markLeader(Mob leader) {
        leader.addTag(LEADER_TAG);
    }

    static void track(Entity entity) {
        if (entity instanceof Mob mob && entity.entityTags().contains(LEADER_TAG)) {
            LOADED_LEADERS.add(mob);
        }
    }

    static void untrack(Entity entity) {
        if (entity instanceof Mob mob) {
            LOADED_LEADERS.remove(mob);
        }
    }

    static void serverStopped() {
        LOADED_LEADERS.clear();
        auraNanos = 0;
        auraRuns = 0;
    }

    /**
     * Spawns up to {@code wanted} followers around a leader that has just joined the level, as long as the natural
     * spawner's mob caps have room for each one.
     */
    static void spawnFollowers(Mob leader, ServerLevel level, int wanted, MobScaling.Factor factor) {
        NaturalSpawner.SpawnState state = level.getChunkSource().getLastSpawnState();
        if (state == null) {
            return;
        }
        SpawnStateInvoker caps = (SpawnStateInvoker) state;
        MobCategory category = leader.getType().getCategory();
        RandomSource random = leader.getRandom();
        for (int follower = 0; follower < wanted; follower++) {
            if (!caps.vanillaPlus$canSpawnGlobally(category)) {
                return;
            }
            BlockPos pos = findSpot(leader, level, random);
            if (pos == null || !caps.vanillaPlus$canSpawnLocally(category, ChunkPos.containing(pos))) {
                continue;
            }
            Mob mob = createFollower(leader, level, pos, random);
            if (mob == null) {
                continue;
            }
            HarderMobs.harden(mob, level, factor, ServerConfig.get(), false);
            mob.addTag(FOLLOWER_TAG);
            mob.addTag(packTag(leader));
            level.addFreshEntityWithPassengers(mob);
            caps.vanillaPlus$countSpawn(mob, level.getChunk(pos));
        }
    }

    private static BlockPos findSpot(Mob leader, ServerLevel level, RandomSource random) {
        EntityType<?> type = leader.getType();
        BlockPos origin = leader.blockPosition();
        LevelData.RespawnData spawn = level.getRespawnData();
        for (int attempt = 0; attempt < PLACEMENT_TRIES; attempt++) {
            BlockPos pos = origin.offset(Mth.nextInt(random, -SPREAD, SPREAD), Mth.nextInt(random, -1, 1), Mth.nextInt(random, -SPREAD, SPREAD));
            Vec3 centre = Vec3.atBottomCenterOf(pos);
            if (level.hasNearbyAlivePlayer(centre.x, centre.y, centre.z, MIN_PLAYER_DISTANCE)) {
                continue;
            }
            if (spawn.dimension() == level.dimension() && spawn.pos().closerToCenterThan(centre, MIN_PLAYER_DISTANCE)) {
                continue;
            }
            if (SpawnPlacements.isSpawnPositionOk(type, level, pos)
                    && SpawnPlacements.checkSpawnRules(type, level, EntitySpawnReason.NATURAL, pos, random)
                    && level.noCollision(type.getSpawnAABB(centre.x, centre.y, centre.z))) {
                return pos;
            }
        }
        return null;
    }

    private static Mob createFollower(Mob leader, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!(leader.getType().create(level, EntitySpawnReason.NATURAL) instanceof Mob mob)) {
            return null;
        }
        mob.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, random.nextFloat() * 360, 0);
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.NATURAL, null);
        // The follower is made harder here, as a follower; joining the level must not treat it again.
        ((FreshSpawn) mob).vanillaPlus$takeSpawnReason();
        return mob;
    }

    /** Once a second, every loaded leader strengthens the followers of its own pack near it. */
    static void tick(MinecraftServer server) {
        ServerConfig config = ServerConfig.get();
        if (!config.mobPacks || server.getTickCount() % AURA_INTERVAL_TICKS != 0 || LOADED_LEADERS.isEmpty()) {
            return;
        }
        long started = System.nanoTime();
        int amplifier = config.mobPackLeaderBonus - 1;
        for (Mob leader : List.copyOf(LOADED_LEADERS)) {
            if (!leader.isAlive() || !(leader.level() instanceof ServerLevel level)) {
                continue;
            }
            String pack = packTag(leader);
            AABB area = leader.getBoundingBox().inflate(AURA_RADIUS);
            for (Mob follower : level.getEntitiesOfClass(Mob.class, area, mob -> mob.isAlive() && mob.entityTags().contains(pack))) {
                follower.addEffect(new MobEffectInstance(MobEffects.STRENGTH, AURA_DURATION_TICKS, amplifier, true, true, false), leader);
                follower.addEffect(new MobEffectInstance(MobEffects.SPEED, AURA_DURATION_TICKS, 0, true, true, false), leader);
            }
        }
        auraNanos += System.nanoTime() - started;
        auraRuns++;
    }

    /** When a leader dies its followers lose the aura, are weakened for a while and forget whom they were chasing. */
    static void leaderDied(LivingEntity leader) {
        if (!(leader instanceof Mob mob) || !leader.entityTags().contains(LEADER_TAG) || !ServerConfig.get().mobPacks
                || !(leader.level() instanceof ServerLevel level)) {
            return;
        }
        LOADED_LEADERS.remove(mob);
        String pack = packTag(leader);
        AABB area = leader.getBoundingBox().inflate(LEADERLESS_RADIUS);
        for (Mob follower : level.getEntitiesOfClass(Mob.class, area, other -> other.isAlive() && other.entityTags().contains(pack))) {
            follower.removeEffect(MobEffects.STRENGTH);
            follower.removeEffect(MobEffects.SPEED);
            follower.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, LEADERLESS_WEAKNESS_TICKS, 0));
            follower.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, LEADERLESS_SLOWNESS_TICKS, 0));
            follower.setTarget(null);
            follower.removeTag(pack);
        }
    }

    /** How many leaders are loaded and what their aura has cost on average, for the difficulty command. */
    static String auraReport() {
        double averageMicros = auraRuns == 0 ? 0 : auraNanos / 1000.0 / auraRuns;
        return String.format(Locale.ROOT, "%d loaded, aura %.1f µs a second on average over %d runs",
                LOADED_LEADERS.size(), averageMicros, auraRuns);
    }
}
