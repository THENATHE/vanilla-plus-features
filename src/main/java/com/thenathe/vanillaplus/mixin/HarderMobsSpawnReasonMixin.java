package com.thenathe.vanillaplus.mixin;

import com.thenathe.vanillaplus.mobs.FreshSpawn;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.level.ServerLevelAccessor;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Remembers why a mob was finalized. Every mob's own {@code finalizeSpawn} calls up to this one, so the reason is
 * known for every spawn that goes through vanilla's spawning, and for nothing loaded from a save.
 */
@Mixin(Mob.class)
abstract class HarderMobsSpawnReasonMixin implements FreshSpawn {
    @Unique
    private @Nullable EntitySpawnReason vanillaPlus$spawnReason;

    @Inject(method = "finalizeSpawn", at = @At("HEAD"))
    private void vanillaPlus$rememberReason(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
                                           @Nullable SpawnGroupData groupData, CallbackInfoReturnable<SpawnGroupData> callback) {
        vanillaPlus$spawnReason = reason;
    }

    @Override
    public void vanillaPlus$setSpawnReason(EntitySpawnReason reason) {
        vanillaPlus$spawnReason = reason;
    }

    @Override
    public @Nullable EntitySpawnReason vanillaPlus$takeSpawnReason() {
        EntitySpawnReason reason = vanillaPlus$spawnReason;
        vanillaPlus$spawnReason = null;
        return reason;
    }
}
