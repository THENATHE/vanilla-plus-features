package com.thenathe.vanillaplus.catchup.kind;

import com.thenathe.vanillaplus.catchup.model.Ageing;
import com.thenathe.vanillaplus.config.ServerConfig;
import java.util.random.RandomGenerator;
import net.minecraft.world.entity.AgeableMob;

/**
 * Baby animals (and villagers) growing up, and grown ones' breeding cooldowns running down, exactly as the ticks
 * would have. An age locked with a golden dandelion stays locked.
 */
final class GrowingUp implements MobKind {
    @Override
    public boolean isEnabled(ServerConfig config) {
        return config.catchUpBabies;
    }

    @Override
    public boolean covers(AgeableMob mob) {
        return true;
    }

    @Override
    public void catchUp(AgeableMob mob, long elapsed, ServerConfig config, RandomGenerator random) {
        int age = mob.getAge();
        int grown = Ageing.after(age, !mob.canAgeUp(), elapsed);
        if (grown != age) {
            mob.setAge(grown);
        }
    }
}
