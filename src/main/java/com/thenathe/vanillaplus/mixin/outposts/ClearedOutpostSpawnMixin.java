package com.thenathe.vanillaplus.mixin.outposts;

import com.thenathe.vanillaplus.outposts.ClearableOutposts;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.chunk.ChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Inside a cleared outpost, natural monster spawning finds nothing to spawn: neither the outpost's pillagers nor the
 * biome's own monsters. This is the one list both picking a mob and checking its spot read.
 */
@Mixin(NaturalSpawner.class)
public abstract class ClearedOutpostSpawnMixin {
    @Inject(method = "mobsAt", at = @At("HEAD"), cancellable = true)
    private static void vanillaPlus$quietWhenCleared(ServerLevel level, StructureManager structureManager, ChunkGenerator generator,
                                                     MobCategory category, BlockPos pos,
                                                     CallbackInfoReturnable<WeightedList<MobSpawnSettings.SpawnerData>> callback) {
        if (ClearableOutposts.silenced(level, category, pos)) {
            callback.setReturnValue(WeightedList.of());
        }
    }
}
