package com.thenathe.vanillaplus.mixin;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Vanilla's own mob cap checks, so a pack's followers count against the caps like any other spawn. */
@Mixin(NaturalSpawner.SpawnState.class)
public interface SpawnStateInvoker {
    @Invoker("canSpawnForCategoryGlobal")
    boolean vanillaPlus$canSpawnGlobally(MobCategory category);

    @Invoker("canSpawnForCategoryLocal")
    boolean vanillaPlus$canSpawnLocally(MobCategory category, ChunkPos chunk);

    @Invoker("afterSpawn")
    void vanillaPlus$countSpawn(Mob mob, ChunkAccess chunk);
}
