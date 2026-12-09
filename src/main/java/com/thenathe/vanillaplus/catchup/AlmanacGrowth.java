package com.thenathe.vanillaplus.catchup;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.OptionalDouble;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Asks Almanac, the seasons mod, about plant growth, when it is installed. Almanac owns snow, ice and seasonal
 * growth; catch-up only ever grows plants the way the season would have let them grow.
 *
 * <p>Almanac is optional and looked up by its public API's calls, not by version: each call is used if it is there.
 * <ul>
 * <li>{@code AlmanacApi.catchesUpGrowth()}: true when Almanac catches up plant growth in returning chunks itself, so
 * this leaves plants alone (furnaces and animals still catch up here).</li>
 * <li>{@code AlmanacApi.growthRateOver(Level, BlockPos, long ticks)}: the average factor Almanac applies to a plant's
 * chance of growing on a random tick at that place, over the last {@code ticks} ticks of the world clock; empty
 * where it applies none.</li>
 * </ul>
 * Almanac 1.2.2 has neither, and doesn't change growth at all, so a loaded chunk grows at vanilla's rate under it and
 * catch-up does the same.
 */
final class AlmanacGrowth {
    private static final Logger LOGGER = LoggerFactory.getLogger("vanilla_plus_features");
    private static final String API = "com.thenathe.almanac.api.AlmanacApi";
    /** A factor beyond this would be a mistake on the other side; it is held here rather than trusted. */
    private static final double MOST_RATE = 10;

    private static MethodHandle growthRateOver;
    private static boolean catchesUpGrowth;

    private AlmanacGrowth() {
    }

    static void serverStarting() {
        growthRateOver = null;
        catchesUpGrowth = false;
        if (!FabricLoader.getInstance().isModLoaded("almanac")) {
            return;
        }
        Class<?> api;
        try {
            api = Class.forName(API);
        } catch (ClassNotFoundException | LinkageError missing) {
            return;
        }
        MethodHandles.Lookup lookup = MethodHandles.publicLookup();
        try {
            MethodHandle catchesUp = lookup.findStatic(api, "catchesUpGrowth", MethodType.methodType(boolean.class));
            catchesUpGrowth = (boolean) catchesUp.invokeExact();
        } catch (NoSuchMethodException | IllegalAccessException absent) {
            catchesUpGrowth = false;
        } catch (Throwable failed) {
            LOGGER.warn("Almanac's catchesUpGrowth failed; catching plants up here as usual", failed);
        }
        try {
            growthRateOver = lookup.findStatic(api, "growthRateOver",
                    MethodType.methodType(OptionalDouble.class, Level.class, BlockPos.class, long.class));
        } catch (NoSuchMethodException | IllegalAccessException absent) {
            growthRateOver = null;
        }
        LOGGER.info("Time keeps passing: Almanac found; {}.", catchesUpGrowth ? "Almanac catches plants up itself"
                : growthRateOver != null ? "plants grow at its seasonal rates" : "it doesn't change growth rates");
    }

    /** Whether Almanac catches plants up itself, so this mustn't. */
    static boolean catchesUpGrowth() {
        return catchesUpGrowth;
    }

    /** The growth factor at a place over the last {@code ticks} ticks; 1 when nothing changes it. */
    static double rate(Level level, BlockPos pos, long ticks) {
        MethodHandle handle = growthRateOver;
        if (handle == null) {
            return 1;
        }
        try {
            OptionalDouble rate = (OptionalDouble) handle.invokeExact(level, pos, ticks);
            double value = rate.orElse(1);
            return Double.isFinite(value) ? Math.clamp(value, 0, MOST_RATE) : 1;
        } catch (Throwable failed) {
            growthRateOver = null;
            LOGGER.warn("Almanac's growthRateOver failed; plants grow at vanilla's rate from now on", failed);
            return 1;
        }
    }
}
