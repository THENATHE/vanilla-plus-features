package com.thenathe.vanillaplus.mixin.mobcounts;

import com.thenathe.vanillaplus.mobcounts.MobCounts;
import com.thenathe.vanillaplus.mobcounts.NearPlayerMobs;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.LocalMobCapCalculator;
import net.minecraft.world.level.NaturalSpawner;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Per-player mode: vanilla's global check, made once per tick and category, becomes the ceiling over mobs near
 * players. Vanilla's per-player check is left as it is.
 */
@Mixin(NaturalSpawner.SpawnState.class)
public abstract class SpawnStateMixin {
    @Shadow @Final private LocalMobCapCalculator localMobCapCalculator;

    @Inject(method = "canSpawnForCategoryGlobal", at = @At("HEAD"), cancellable = true)
    private void vanillaPlus$perPlayerCeiling(MobCategory category, CallbackInfoReturnable<Boolean> callback) {
        if (MobCounts.perPlayerMode()) {
            NearPlayerMobs near = (NearPlayerMobs) localMobCapCalculator;
            callback.setReturnValue(MobCounts.underCeiling(category, near.vanillaPlus$mobsNearPlayers(category),
                    near.vanillaPlus$level().players()));
        }
    }
}
