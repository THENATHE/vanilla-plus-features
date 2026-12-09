package com.thenathe.vanillaplus.catchup;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.clock.ClockInstance;
import net.minecraft.world.clock.ClockManager;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.timeline.Timeline;

/**
 * How dark the sky was over a stretch of past time, for plants that only grow by daylight (saplings check the light
 * with the sky's darkening of the moment, unlike crops). The dimension's own timelines are sampled once over a whole
 * day, through a clock of our own set to each moment, so any day length or light curve a datapack gives is followed.
 *
 * <p>The weather isn't known for past time and is taken as clear; rain darkens the sky a little, so a sapling under
 * open sky can come out slightly ahead of one that stayed loaded through a rainy day.
 */
final class SkyLight {
    /** The sky changes slowly; one sample a second is far finer than the light levels it is read in. */
    static final int SAMPLE_TICKS = 20;
    private static final int LIGHT_LEVELS = 16;

    private final int periodSamples;
    /** Per light level d: how many samples from the start of the day up to each sample have darkening of at most d. */
    private final int[][] darkAtMost;
    private final ServerLevel level;
    private final Optional<Holder<WorldClock>> clock;

    private SkyLight(ServerLevel level, Optional<Holder<WorldClock>> clock, int[] darkness) {
        this.level = level;
        this.clock = clock;
        this.periodSamples = darkness.length;
        this.darkAtMost = new int[LIGHT_LEVELS][darkness.length + 1];
        for (int d = 0; d < LIGHT_LEVELS; d++) {
            for (int i = 0; i < darkness.length; i++) {
                darkAtMost[d][i + 1] = darkAtMost[d][i] + (darkness[i] <= d ? 1 : 0);
            }
        }
    }

    /** The day's darkening, or a table of nothing when the dimension has no day cycle to sample. */
    static SkyLight of(ServerLevel level) {
        DimensionType type = level.dimensionType();
        Set<Integer> periods = new HashSet<>();
        boolean unperiodic = false;
        for (Holder<Timeline> timeline : type.timelines()) {
            if (timeline.value().attributes().contains(EnvironmentAttributes.SKY_LIGHT_LEVEL)) {
                Optional<Integer> period = timeline.value().periodTicks();
                unperiodic |= period.isEmpty();
                period.ifPresent(periods::add);
            }
        }
        if (unperiodic || periods.size() != 1) {
            return new SkyLight(level, Optional.empty(), new int[0]);
        }
        int period = periods.iterator().next();
        SampledClock sampledClock = new SampledClock();
        EnvironmentAttributeSystem.Builder builder = EnvironmentAttributeSystem.builder().addConstantLayer(type.attributes());
        for (Holder<Timeline> timeline : type.timelines()) {
            builder.addTimelineLayer(timeline, sampledClock);
        }
        EnvironmentAttributeSystem sky = builder.build();
        int[] darkness = new int[Math.max(1, period / SAMPLE_TICKS)];
        for (int i = 0; i < darkness.length; i++) {
            sampledClock.totalTicks = (long) i * SAMPLE_TICKS;
            sky.invalidateTickCache();
            darkness[i] = (int) (15.0F - sky.getDimensionValue(EnvironmentAttributes.SKY_LIGHT_LEVEL));
        }
        return new SkyLight(level, type.defaultClock(), darkness);
    }

    /**
     * Of the last {@code ticks} ticks, how many had the sky darkened by at most {@code maxDarkness}. When the day
     * isn't moving (no day cycle, the clock paused, or the advance-time game rule off) the sky stayed as it is now.
     */
    long ticksDarkAtMost(long ticks, int maxDarkness) {
        if (maxDarkness < 0) {
            return 0;
        }
        if (maxDarkness >= LIGHT_LEVELS - 1) {
            return ticks;
        }
        ClockInstance instance = clock.map(holder -> level.clockManager().getInstance(holder)).orElse(null);
        boolean dayMoves = instance != null && periodSamples > 0 && !instance.isPaused()
                && level.getGameRules().get(GameRules.ADVANCE_TIME);
        if (!dayMoves) {
            return level.getSkyDarken() <= maxDarkness ? ticks : 0;
        }
        long end = Math.floorDiv(instance.totalTicks(), SAMPLE_TICKS);
        long start = end - Math.ceilDiv(ticks, SAMPLE_TICKS);
        return Math.min(ticks, samplesBetween(start, end, maxDarkness) * SAMPLE_TICKS);
    }

    /** Samples in [start, end) with darkening of at most d, counted around the day as often as it wraps. */
    private long samplesBetween(long start, long end, int d) {
        return upTo(end, d) - upTo(start, d);
    }

    private long upTo(long sample, int d) {
        long days = Math.floorDiv(sample, periodSamples);
        int rest = (int) Math.floorMod(sample, (long) periodSamples);
        return days * darkAtMost[d][periodSamples] + darkAtMost[d][rest];
    }

    /** A clock that stands wherever it is set, for asking a timeline about a moment other than now. */
    private static final class SampledClock implements ClockManager, ClockInstance {
        private long totalTicks;

        @Override
        public ClockInstance getInstance(Holder<WorldClock> definition) {
            return this;
        }

        @Override
        public long totalTicks() {
            return totalTicks;
        }

        @Override
        public float partialTick() {
            return 0;
        }

        @Override
        public float rate() {
            return 1;
        }

        @Override
        public boolean isPaused() {
            return false;
        }
    }
}
