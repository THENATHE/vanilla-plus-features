package com.thenathe.vanillaplus.mixin;

import com.thenathe.vanillaplus.mobs.HarderMobs;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Mobs placed while a chunk generates (a structure's guardians, a witch hut's witch) are saved into the new chunk
 * here, on a world generation thread, instead of joining a level. Only equipment and elite changes apply to them.
 */
@Mixin(WorldGenRegion.class)
abstract class HarderMobsWorldGenMixin {
    @Inject(method = "addFreshEntity", at = @At("HEAD"))
    private void vanillaPlus$beforeAdding(Entity entity, CallbackInfoReturnable<Boolean> callback) {
        if (entity instanceof Mob mob) {
            HarderMobs.beforeGenerating(mob, (WorldGenRegion) (Object) this);
        }
    }
}
