package com.thenathe.vanillaplus.mobcounts;

import com.thenathe.vanillaplus.config.ServerConfig;
import java.util.List;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.entity.MobCategory;

/**
 * How many mobs of each category may spawn around each player, and the per-player mode.
 *
 * <p>Vanilla 26.4 runs two checks before a category spawns (see {@code NaturalSpawner}). A per-player check: a chunk
 * may spawn a category while any non-spectator player within 128 blocks has fewer than the category's count of its
 * mobs within 128 blocks. And a global check over the whole dimension: every non-persistent mob in a loaded chunk,
 * near a player or not, counts against {@code count × spawnable chunks ÷ 289}, which is the count once per player
 * when players are far apart and less when their areas overlap. The counts here replace vanilla's fixed numbers in
 * both checks. Per-player mode replaces only the global check, with a ceiling that counts mobs near players.
 */
public final class MobCounts {
    private MobCounts() {
    }

    public static void initialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> MobCountCommand.register(dispatcher));
    }

    public static boolean active() {
        return ServerConfig.get().mobCounts;
    }

    /** The count for {@code category}, or -1 to leave vanilla's own (the misc category never spawns naturally). */
    public static int count(MobCategory category) {
        ServerConfig config = ServerConfig.get();
        return switch (category) {
            case MONSTER -> config.monsterCount;
            case CREATURE -> config.creatureCount;
            case AMBIENT -> config.ambientCount;
            case AXOLOTLS -> config.axolotlCount;
            case UNDERGROUND_WATER_CREATURE -> config.undergroundWaterCreatureCount;
            case WATER_CREATURE -> config.waterCreatureCount;
            case WATER_AMBIENT -> config.waterAmbientCount;
            case MISC -> -1;
        };
    }

    public static boolean perPlayerMode() {
        ServerConfig config = ServerConfig.get();
        return config.mobCounts && config.perPlayerSpawning;
    }

    /**
     * The per-player mode's replacement for vanilla's global check: whether the mobs near players in a dimension
     * are still under the ceiling, {@code count × players who get a share}. With the ceiling off, only the
     * per-player check decides.
     */
    public static boolean underCeiling(MobCategory category, int mobsNearPlayers, List<ServerPlayer> players) {
        ServerConfig config = ServerConfig.get();
        if (!config.spawnCeiling) {
            return true;
        }
        return mobsNearPlayers < ceiling(count(category), sharingPlayers(players, config));
    }

    public static int ceiling(int count, int sharingPlayers) {
        return count * sharingPlayers;
    }

    /**
     * Players who add a share to the ceiling: those who aren't spectating and, with the AFK rule on, have acted
     * recently. A dimension with players in it always gets at least one share, so one AFK player still sees mobs.
     */
    public static int sharingPlayers(List<ServerPlayer> players, ServerConfig config) {
        long now = Util.getMillis();
        long afkAfter = config.afkMinutes * 60_000L;
        int present = 0;
        int sharing = 0;
        for (ServerPlayer player : players) {
            if (player.isSpectator()) {
                continue;
            }
            present++;
            if (!config.afkPlayersShareless || !isAfk(player.getLastActionTime(), now, afkAfter)) {
                sharing++;
            }
        }
        return present > 0 ? Math.max(1, sharing) : 0;
    }

    static boolean isAfk(long lastActionMillis, long nowMillis, long afkAfterMillis) {
        return lastActionMillis > 0 && nowMillis - lastActionMillis >= afkAfterMillis;
    }
}
