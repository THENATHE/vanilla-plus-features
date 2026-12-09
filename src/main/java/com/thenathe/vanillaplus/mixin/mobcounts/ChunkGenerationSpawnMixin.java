package com.thenathe.vanillaplus.mixin.mobcounts;

import com.thenathe.vanillaplus.mobcounts.MobCounts;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.ServerLevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * New chunks get their own animals when they generate, outside the mob caps. A creature count of 0 switches that
 * off too, so 0 means no new animals at all; any other count leaves it as vanilla does it.
 */
@Mixin(NaturalSpawner.class)
public abstract class ChunkGenerationSpawnMixin {
    @Inject(method = "spawnMobsForChunkGeneration", at = @At("HEAD"), cancellable = true)
    private static void vanillaPlus$noAnimalsAtZero(ServerLevelAccessor level, BlockPos sourcePos, ChunkPos chunkPos,
                                                    RandomSource random, CallbackInfo callback) {
        if (MobCounts.active() && MobCounts.count(MobCategory.CREATURE) == 0) {
            callback.cancel();
        }
    }
}
