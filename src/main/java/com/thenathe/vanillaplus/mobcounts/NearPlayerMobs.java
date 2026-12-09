package com.thenathe.vanillaplus.mobcounts;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobCategory;

/**
 * Added to vanilla's per-player mob counter: how many mobs of a category are within spawning range (128 blocks) of
 * at least one player, each counted once however many players are near it. Counted only in per-player mode.
 */
public interface NearPlayerMobs {
    int vanillaPlus$mobsNearPlayers(MobCategory category);

    ServerLevel vanillaPlus$level();
}
