package com.thenathe.vanillaplus.catchup;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.thenathe.vanillaplus.VanillaPlusFeatures;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * The clock catch-up measures time by: the overworld's game time plus every night slept through. Game time runs
 * only while the server runs and isn't frozen, so a server that is off changes nothing; sleeping moves it on by the
 * night skipped. Time commands ({@code /time set}, {@code /time add}) don't move it, so they can't cause a burst of
 * growth.
 *
 * <p>Also kept here: when the feature was last switched on. A chunk or animal last seen before then kept running
 * normally while the feature was off, so its old stamp says nothing and it starts counting afresh.
 */
public final class CatchUpClock extends SavedData {
    private static final Codec<CatchUpClock> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.LONG.optionalFieldOf("slept_ticks", 0L).forGetter(clock -> clock.sleptTicks),
            Codec.LONG.optionalFieldOf("enabled_since", 0L).forGetter(clock -> clock.enabledSince),
            Codec.BOOL.optionalFieldOf("enabled", false).forGetter(clock -> clock.enabled)
    ).apply(instance, CatchUpClock::new));
    public static final SavedDataType<CatchUpClock> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(VanillaPlusFeatures.MOD_ID, "catch_up"), CatchUpClock::new, CODEC, null);

    private long sleptTicks;
    private long enabledSince;
    private boolean enabled;

    private CatchUpClock() {
    }

    private CatchUpClock(long sleptTicks, long enabledSince, boolean enabled) {
        this.sleptTicks = sleptTicks;
        this.enabledSince = enabledSince;
        this.enabled = enabled;
    }

    public static CatchUpClock of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public long now(MinecraftServer server) {
        return server.overworld().getGameTime() + sleptTicks;
    }

    void addSleptTicks(long ticks) {
        if (ticks > 0) {
            sleptTicks += ticks;
            setDirty();
        }
    }

    long enabledSince() {
        return enabledSince;
    }

    /** Records the feature being on or off; returns true when it has just been switched on. */
    boolean noteEnabled(boolean enabledNow, long clock) {
        if (enabledNow == enabled) {
            return false;
        }
        enabled = enabledNow;
        if (enabledNow) {
            enabledSince = clock;
        }
        setDirty();
        return enabledNow;
    }
}
