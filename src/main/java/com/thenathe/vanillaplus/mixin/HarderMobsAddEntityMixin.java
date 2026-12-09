package com.thenathe.vanillaplus.mixin;

import com.thenathe.vanillaplus.mobs.HarderMobs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A freshly spawned mob is made harder just before it joins the level, after its own spawning code and any spawner
 * equipment are done, so players never see it change. A pack leader's followers join right after it.
 */
@Mixin(ServerLevel.class)
abstract class HarderMobsAddEntityMixin {
    @Inject(method = "addFreshEntity", at = @At("HEAD"))
    private void vanillaPlus$beforeAdding(Entity entity, CallbackInfoReturnable<Boolean> callback) {
        if (entity instanceof Mob mob) {
            HarderMobs.beforeAdding(mob, (ServerLevel) (Object) this);
        }
    }

    @Inject(method = "addFreshEntity", at = @At("RETURN"))
    private void vanillaPlus$afterAdding(Entity entity, CallbackInfoReturnable<Boolean> callback) {
        if (entity instanceof Mob mob) {
            HarderMobs.afterAdding(mob, (ServerLevel) (Object) this, callback.getReturnValueZ());
        }
    }
}
