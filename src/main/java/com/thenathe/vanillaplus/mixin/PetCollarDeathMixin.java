package com.thenathe.vanillaplus.mixin;

import com.thenathe.vanillaplus.petcare.PetCollars;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Saves a pet that leaves a collar as it dies, before anything drops. The saved pet keeps its equipment, inventory and experience,
 * so its death drops nothing: dropping them too would copy them when the pet comes back.
 */
@Mixin(LivingEntity.class)
abstract class PetCollarDeathMixin {
    @Shadow
    protected boolean dead;

    @Unique
    private boolean vanillaPlus$savedByCollar;

    @Inject(method = "die", at = @At("HEAD"))
    private void vanillaPlus$saveCollaredPet(DamageSource source, CallbackInfo callback) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (!self.isRemoved() && !dead && !self.level().isClientSide()) {
            vanillaPlus$savedByCollar = PetCollars.saveDyingPet(self);
        }
    }

    @Inject(method = "dropAllDeathLoot", at = @At("HEAD"), cancellable = true)
    private void vanillaPlus$keepWithPet(ServerLevel level, DamageSource source, CallbackInfo callback) {
        if (vanillaPlus$savedByCollar) {
            callback.cancel();
        }
    }
}
