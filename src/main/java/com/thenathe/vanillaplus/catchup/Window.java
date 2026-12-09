package com.thenathe.vanillaplus.catchup;

import java.util.random.RandomGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LightLayer;

/** The stretch of time one chunk is being caught up for, and what its blocks need to know about it. */
public final class Window {
    private final ServerLevel level;
    private final long elapsed;
    private final long draws;
    private final RandomSource random;
    private final RandomGenerator generator;
    private SkyLight sky;

    Window(ServerLevel level, long elapsed, int randomTickSpeed, RandomSource random) {
        this.level = level;
        this.elapsed = elapsed;
        this.draws = RandomTicks.draws(elapsed, randomTickSpeed);
        this.random = random;
        this.generator = new SourceRandom(random);
    }

    public ServerLevel level() {
        return level;
    }

    /** The game ticks being caught up. */
    public long elapsed() {
        return elapsed;
    }

    /** The random-tick draws each section would have made. */
    public long draws() {
        return draws;
    }

    public RandomSource random() {
        return random;
    }

    public RandomGenerator generator() {
        return generator;
    }

    /** The factor a seasons mod applies to growth here; 1 without one. */
    public double growthRate(BlockPos pos) {
        return AlmanacGrowth.rate(level, pos, elapsed);
    }

    /**
     * The draws that fell while a block at {@code lightPos} had light of 9 or more counting the sky's darkening at
     * the time, as saplings need.
     */
    public long daylightDraws(BlockPos lightPos) {
        int blockLight = level.getBrightness(LightLayer.BLOCK, lightPos);
        if (blockLight >= RandomTicks.GROWING_LIGHT) {
            return draws;
        }
        int skyLight = level.getBrightness(LightLayer.SKY, lightPos);
        if (sky == null) {
            sky = CatchUp.skyLight(level);
        }
        long brightTicks = sky.ticksDarkAtMost(elapsed, skyLight - RandomTicks.GROWING_LIGHT);
        return elapsed == 0 ? 0 : draws / elapsed * brightTicks;
    }
}
