package com.thenathe.vanillaplus.catchup;

import com.thenathe.vanillaplus.catchup.kind.Kinds;
import com.thenathe.vanillaplus.catchup.kind.MobKind;
import com.thenathe.vanillaplus.config.ServerConfig;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import java.util.ArrayDeque;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Objects;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * Time keeps passing: chunks and animals that stopped ticking catch up on the time they missed when they tick
 * again, a little each tick within a strict time budget.
 *
 * <p>Every lived-in chunk that ticks is stamped with the catch-up clock (see {@link CatchUpClock}), and so is every
 * animal. A stamp that is more than a tick old when its chunk or animal ticks again means time was missed; that
 * time, up to the longest catch-up, is owed and queued. At the end of each server tick the queue is worked through
 * until the budget for the tick is spent: animals first, as they are quick, then chunks.
 */
public final class CatchUp {
    /** A gap shorter than this, such as a chunk at the edge of view blinking off and on, isn't worth catching up. */
    static final long MIN_GAP_TICKS = 100;
    private static final long TICKS_PER_MINUTE = 20 * 60;
    private static final long TICKS_PER_DAY = 24000;
    private static final long NANOS_PER_MILLISECOND = 1_000_000;

    private static MinecraftServer server;
    private static CatchUpClock clock;
    private static ServerConfig seenConfig;
    private static Kinds kinds;
    private static boolean active;
    private static long now;
    private static long livedInTicks;
    private static long longestCatchUp;
    private static long budgetNanos;
    private static final Map<ServerLevel, Long2ObjectLinkedOpenHashMap<ChunkJob>> chunkJobs = new IdentityHashMap<>();
    private static final ArrayDeque<AgeableMob> mobJobs = new ArrayDeque<>();
    private static final Map<ServerLevel, SkyLight> skyLights = new IdentityHashMap<>();
    static final CatchUpStats stats = new CatchUpStats();

    private CatchUp() {
    }

    public static void initialize() {
        // The attachment has to be registered before the first chunk is read.
        Objects.requireNonNull(ChunkStamp.TYPE);
        ServerLifecycleEvents.SERVER_STARTED.register(CatchUp::serverStarted);
        ServerLifecycleEvents.SERVER_STOPPING.register(CatchUp::serverStopping);
        ServerTickEvents.START_SERVER_TICK.register(CatchUp::startTick);
        ServerTickEvents.END_SERVER_TICK.register(CatchUp::endTick);
        ServerChunkEvents.CHUNK_UNLOAD.register(CatchUp::chunkUnloaded);
        ServerChunkEvents.FULL_CHUNK_STATUS_CHANGE.register(CatchUp::chunkStatusChanged);
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> CatchUpCommands.register(dispatcher));
    }

    private static void serverStarted(MinecraftServer startedServer) {
        server = startedServer;
        clock = CatchUpClock.of(startedServer);
        AlmanacGrowth.serverStarting();
        // Sampling a day of sky light takes a few milliseconds; done here, it never counts against a tick's budget.
        skyLights.clear();
        for (ServerLevel level : startedServer.getAllLevels()) {
            skyLights.put(level, SkyLight.of(level));
        }
        seenConfig = null;
        active = false;
        stats.reset();
    }

    private static void serverStopping(MinecraftServer stoppingServer) {
        // Chunks still ticking have stamps newer than their last save; they must be written with the world.
        for (ServerLevel level : stoppingServer.getAllLevels()) {
            level.getChunkSource().chunkMap.forEachBlockTickingChunk(chunk -> {
                if (chunk.hasAttached(ChunkStamp.TYPE)) {
                    chunk.markUnsaved();
                }
            });
        }
        chunkJobs.clear();
        mobJobs.clear();
        skyLights.clear();
        active = false;
        server = null;
        clock = null;
    }

    private static void startTick(MinecraftServer tickingServer) {
        if (server != tickingServer) {
            return;
        }
        ServerConfig config = ServerConfig.get();
        if (config != seenConfig) {
            applySettings(config);
        }
        if (active) {
            now = clock.now(server);
        }
    }

    private static void applySettings(ServerConfig config) {
        seenConfig = config;
        boolean wasActive = active;
        active = config.catchUp;
        livedInTicks = config.catchUpLivedInMinutes * TICKS_PER_MINUTE;
        longestCatchUp = config.catchUpMaxDays * TICKS_PER_DAY;
        budgetNanos = (long) (config.catchUpBudgetMs * NANOS_PER_MILLISECOND);
        kinds = Kinds.enabled(config, AlmanacGrowth.catchesUpGrowth());
        long clockNow = clock.now(server);
        clock.noteEnabled(active, clockNow);
        if (active && !wasActive) {
            now = clockNow;
        }
        if (!active) {
            chunkJobs.clear();
            mobJobs.clear();
        }
    }

    /** Called as a chunk's random ticks start, each tick. */
    public static void chunkTicked(ServerLevel level, LevelChunk chunk) {
        if (!active) {
            return;
        }
        ChunkStamp stamp = chunk.getAttached(ChunkStamp.TYPE);
        if (stamp == null) {
            if (chunk.getInhabitedTime() >= livedInTicks) {
                chunk.setAttached(ChunkStamp.TYPE, new ChunkStamp(now));
            }
            return;
        }
        long last = stamp.lastTicked();
        stamp.setLastTicked(now);
        // After a slept night every chunk finds the night missing, loaded or not, and catches up on it.
        if (last >= now - 1) {
            return;
        }
        if (last < clock.enabledSince()) {
            // Stamped before the feature was last switched on; the chunk ran normally since. Start counting afresh.
            stamp.takeOwed();
            stamp.setQueued(false);
            return;
        }
        if (chunk.getInhabitedTime() < livedInTicks) {
            return;
        }
        stamp.addOwed(now - last - 1, longestCatchUp);
        if (!stamp.isQueued() && stamp.owed() >= MIN_GAP_TICKS) {
            ChunkPos pos = chunk.getPos();
            chunkJobs.computeIfAbsent(level, key -> new Long2ObjectLinkedOpenHashMap<>())
                    .putIfAbsent(pos.pack(), new ChunkJob(level, pos));
            stamp.setQueued(true);
        }
    }

    /** Called as an animal's tick starts, on both sides. */
    public static void mobTicked(AgeableMob mob) {
        if (!active || !(mob.level() instanceof ServerLevel level)) {
            return;
        }
        CatchUpMob stamped = (CatchUpMob) mob;
        long last = stamped.vanillaPlus$lastTicked();
        stamped.vanillaPlus$setLastTicked(now);
        if (last == CatchUpMob.NO_STAMP || last >= now - 1) {
            return;
        }
        if (last < clock.enabledSince()) {
            stamped.vanillaPlus$setOwed(0);
            return;
        }
        BlockPos pos = mob.blockPosition();
        LevelChunk chunk = level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(pos.getX()),
                SectionPos.blockToSectionCoord(pos.getZ()));
        if (chunk == null || chunk.getInhabitedTime() < livedInTicks) {
            return;
        }
        long owed = stamped.vanillaPlus$owed();
        boolean queued = owed >= MIN_GAP_TICKS;
        owed = Math.min(longestCatchUp, owed + now - last - 1);
        stamped.vanillaPlus$setOwed(owed);
        if (!queued && owed >= MIN_GAP_TICKS) {
            mobJobs.add(mob);
        }
    }

    /** Called after players sleep through the night: the night skipped counts as time passed. */
    public static void nightSlept(ServerLevel level, long clockTicks, float rate) {
        if (clock != null && clockTicks > 0 && rate > 0) {
            clock.addSleptTicks((long) Math.ceil(clockTicks / (double) rate));
        }
    }

    private static void endTick(MinecraftServer tickingServer) {
        if (!active || server != tickingServer) {
            return;
        }
        long start = System.nanoTime();
        if (mobJobs.isEmpty() && chunkJobs.values().stream().allMatch(Long2ObjectLinkedOpenHashMap::isEmpty)) {
            return;
        }
        Budget budget = new Budget(start, budgetNanos);
        while (!mobJobs.isEmpty() && !budget.isSpent()) {
            catchUpMob(mobJobs.poll());
        }
        runChunkJobs(budget);
        stats.tickSpent(System.nanoTime() - start);
    }

    private static void runChunkJobs(Budget budget) {
        for (Long2ObjectLinkedOpenHashMap<ChunkJob> jobs : chunkJobs.values()) {
            while (!jobs.isEmpty()) {
                if (budget.isSpent() || !jobs.get(jobs.firstLongKey()).run(kinds, budget)) {
                    // Broken off part-way; the job carries on next tick.
                    return;
                }
                jobs.removeFirst();
                stats.chunkDone();
            }
        }
    }

    private static void catchUpMob(AgeableMob mob) {
        CatchUpMob stamped = (CatchUpMob) mob;
        long owed = stamped.vanillaPlus$owed();
        stamped.vanillaPlus$setOwed(0);
        if (mob.isRemoved() || !mob.isAlive() || owed <= 0) {
            return;
        }
        long start = System.nanoTime();
        SourceRandom random = new SourceRandom(mob.getRandom());
        for (MobKind kind : kinds.forMob(mob)) {
            kind.catchUp(mob, owed, seenConfig, random);
        }
        stats.stepTook(System.nanoTime() - start, mob.getType().getDescription().getString());
        stats.mobDone();
    }

    private static void chunkUnloaded(ServerLevel level, LevelChunk chunk) {
        Long2ObjectLinkedOpenHashMap<ChunkJob> jobs = chunkJobs.get(level);
        if (jobs != null) {
            jobs.remove(chunk.getPos().pack());
        }
        if (chunk.hasAttached(ChunkStamp.TYPE)) {
            chunk.markUnsaved();
        }
    }

    private static void chunkStatusChanged(ServerLevel level, LevelChunk chunk, FullChunkStatus from, FullChunkStatus to) {
        // A chunk that stops ticking but stays loaded keeps its last stamp; have it written with the next save.
        if (from.isOrAfter(FullChunkStatus.ENTITY_TICKING) && !to.isOrAfter(FullChunkStatus.ENTITY_TICKING)
                && chunk.hasAttached(ChunkStamp.TYPE)) {
            chunk.markUnsaved();
        }
    }

    static SkyLight skyLight(ServerLevel level) {
        return skyLights.computeIfAbsent(level, SkyLight::of);
    }

    static boolean isActive() {
        return active;
    }

    static int queuedChunks() {
        return chunkJobs.values().stream().mapToInt(Long2ObjectLinkedOpenHashMap::size).sum();
    }

    static int queuedMobs() {
        return mobJobs.size();
    }
}
