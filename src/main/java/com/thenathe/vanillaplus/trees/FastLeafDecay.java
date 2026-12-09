package com.thenathe.vanillaplus.trees;

import com.thenathe.vanillaplus.config.ServerConfig;
import it.unimi.dsi.fastutil.longs.Long2LongMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Fast leaf decay. When a leaf's own block tick finds it cut off from every log (distance 7) and it wasn't placed by
 * a player, this schedules one more block tick for it a short random time later. That tick checks again and, if the
 * leaf is still cut off, decays it through vanilla's own decay, so drops and anything else that hooks decay work as
 * usual. Vanilla's random-tick decay carries on beside it.
 *
 * <p>Only vanilla scheduled ticks are used; nothing is added to chunks. A scheduled tick is saved with its chunk, so
 * decay carries on after a chunk unloads. The wait for each leaf is also remembered here, in memory only; a leaf
 * whose wait was forgotten (after a restart) simply waits once more.
 *
 * <p>Tree felling asks for the canopy of a felled tree to decay this way even while the feature is off.
 */
public final class FastLeafDecay {
    /** How long a felled tree's canopy decays fast with the feature off: long enough for the distances to settle. */
    public static final int FELLED_CANOPY_TICKS = 20 * 10;
    /** Leaves can sit up to six blocks from a log, so a felled canopy reaches this far past the felled logs. */
    public static final int CANOPY_REACH = LeavesBlock.DECAY_DISTANCE;
    /** Break particles shown for each decaying leaf, and the volume of its optional sound. */
    public static final int PARTICLE_COUNT = 8;
    public static final double PARTICLE_SPREAD = 0.25;
    public static final float SOUND_VOLUME = 0.35F;
    /** Waits older than this are forgotten: the leaf was broken or replaced before its decay was due. */
    private static final int FORGET_AFTER_TICKS = 20 * 30;
    private static final int CLEANUP_INTERVAL_TICKS = 20 * 10;
    private static final long NOT_WAITING = Long.MIN_VALUE;

    private static final Map<ResourceKey<Level>, Long2LongMap> WAITING = new HashMap<>();
    private static final List<FelledCanopy> FELLED = new ArrayList<>();

    private record FelledCanopy(ResourceKey<Level> level, BoundingBox area, long until) {
    }

    private FastLeafDecay() {
    }

    public static boolean decaying(BlockState state) {
        return state.getBlock() instanceof LeavesBlock && !state.getValue(LeavesBlock.PERSISTENT)
                && state.getValue(LeavesBlock.DISTANCE) == LeavesBlock.DECAY_DISTANCE;
    }

    /**
     * Runs at the start of a leaf's block tick. Returns true when it handled the tick (vanilla's distance update is
     * then skipped, since the leaf was already cut off).
     *
     * @param newDistance the leaf's distance as vanilla's tick would now work it out
     */
    public static boolean beforeTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, IntSupplier newDistance) {
        if (!active() || !decaying(state) || !applies(level, pos)) {
            return false;
        }
        Long2LongMap waiting = waiting(level);
        if (newDistance.getAsInt() < LeavesBlock.DECAY_DISTANCE) {
            // Joined to a log again; vanilla's tick lowers the distance.
            waiting.remove(pos.asLong());
            return false;
        }
        long due = waiting.getOrDefault(pos.asLong(), NOT_WAITING);
        if (due == NOT_WAITING) {
            startWaiting(state, level, pos, random);
            return true;
        }
        if (!DecayTiming.isDue(due, level.getGameTime())) {
            // An earlier tick, queued by a neighbour before the wait began, took the place of the wait's own tick
            // (the game keeps one per block), so queue it again for the rest of the wait.
            level.scheduleTick(pos, state.getBlock(), (int) (due - level.getGameTime()));
            return true;
        }
        waiting.remove(pos.asLong());
        decay(state, level, pos, random);
        return true;
    }

    /** Runs after a leaf's block tick: a leaf that has just been cut off starts its wait. */
    public static void afterTick(ServerLevel level, BlockPos pos, RandomSource random) {
        if (!active()) {
            return;
        }
        BlockState state = level.getBlockState(pos);
        if (decaying(state) && applies(level, pos) && !waiting(level).containsKey(pos.asLong())) {
            startWaiting(state, level, pos, random);
        }
    }

    /** Whether leaves of a different kind count toward a leaf's distance (the "same kind only" rule). */
    public static boolean ignoresNeighbour(BlockState leaf, BlockState neighbour) {
        ServerConfig config = ServerConfig.get();
        return config.fastLeafDecay && config.leafDecaySameKind
                && neighbour.getBlock() instanceof LeavesBlock && neighbour.getBlock() != leaf.getBlock()
                && !neighbour.is(BlockTags.PREVENTS_NEARBY_LEAF_DECAY);
    }

    /** Makes the canopy around felled logs decay fast for a while, whatever the setting. */
    public static void felledCanopy(ServerLevel level, BoundingBox logs) {
        FELLED.add(new FelledCanopy(level.dimension(), logs.inflatedBy(CANOPY_REACH), level.getGameTime() + FELLED_CANOPY_TICKS));
    }

    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % CLEANUP_INTERVAL_TICKS != 0) {
            return;
        }
        for (ServerLevel level : server.getAllLevels()) {
            Long2LongMap waiting = WAITING.get(level.dimension());
            if (waiting != null && !waiting.isEmpty()) {
                long forgetBefore = level.getGameTime() - FORGET_AFTER_TICKS;
                waiting.values().removeIf(due -> due < forgetBefore);
            }
        }
        FELLED.removeIf(canopy -> {
            ServerLevel level = server.getLevel(canopy.level());
            return level == null || level.getGameTime() > canopy.until();
        });
    }

    public static void serverStopped() {
        WAITING.clear();
        FELLED.clear();
    }

    /** Whether anything decays fast at the moment: the feature, or a canopy felled in the last few seconds. */
    private static boolean active() {
        return ServerConfig.get().fastLeafDecay || !FELLED.isEmpty();
    }

    private static boolean applies(ServerLevel level, BlockPos pos) {
        if (ServerConfig.get().fastLeafDecay) {
            return true;
        }
        for (FelledCanopy canopy : FELLED) {
            if (canopy.level() == level.dimension() && level.getGameTime() <= canopy.until() && canopy.area().isInside(pos)) {
                return true;
            }
        }
        return false;
    }

    private static Long2LongMap waiting(ServerLevel level) {
        return WAITING.computeIfAbsent(level.dimension(), key -> new Long2LongOpenHashMap());
    }

    private static void startWaiting(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        ServerConfig config = ServerConfig.get();
        int delay = DecayTiming.delay(config.leafDecayMinTicks, config.leafDecayMaxTicks, random::nextInt);
        waiting(level).put(pos.asLong(), level.getGameTime() + delay);
        level.scheduleTick(pos, state.getBlock(), delay);
    }

    private static void decay(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        ServerConfig config = ServerConfig.get();
        if (config.leafDecayParticles) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 0.5,
                    pos.getZ() + 0.5, PARTICLE_COUNT, PARTICLE_SPREAD, PARTICLE_SPREAD, PARTICLE_SPREAD, 0.0);
        }
        if (config.leafDecaySound) {
            state.getSounds(level).breakSound().ifPresent(sound ->
                    level.playSound(null, pos, sound.value(), SoundSource.BLOCKS, SOUND_VOLUME, 0.8F + random.nextFloat() * 0.4F));
        }
        // Vanilla's own decay: the leaf's random tick drops its loot and removes it while it is still cut off.
        state.randomTick(level, pos, random);
    }
}
