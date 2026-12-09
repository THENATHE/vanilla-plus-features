package com.thenathe.vanillaplus.catchup.kind;

import com.thenathe.vanillaplus.config.ServerConfig;
import java.util.random.RandomGenerator;
import net.minecraft.world.entity.AgeableMob;

/** A kind of animal that catches up on ticks it missed. Animals keep their own time, apart from their chunk's. */
public interface MobKind {
    boolean isEnabled(ServerConfig config);

    boolean covers(AgeableMob mob);

    /** Runs the animal forward by {@code elapsed} ticks. */
    void catchUp(AgeableMob mob, long elapsed, ServerConfig config, RandomGenerator random);
}
