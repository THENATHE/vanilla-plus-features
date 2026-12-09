package com.thenathe.vanillaplus.mobs;

import net.minecraft.world.entity.EntitySpawnReason;
import org.jspecify.annotations.Nullable;

/**
 * A mob remembers why it was last finalized until it is added to a level. Mobs loaded from a save, moved between
 * dimensions or copied never pass {@code finalizeSpawn}, so they have no reason and the harder-mobs features leave
 * them exactly as they are.
 */
public interface FreshSpawn {
    void vanillaPlus$setSpawnReason(EntitySpawnReason reason);

    /** The reason, cleared so a mob is only ever treated once. */
    @Nullable EntitySpawnReason vanillaPlus$takeSpawnReason();
}
