package com.thenathe.vanillaplus.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.thenathe.vanillaplus.features.UnbreakableLeads;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Before vanilla checks a leash's length, an entity too far from its holder is brought back to it. */
@Mixin(Entity.class)
abstract class LeashTickMixin {
    @WrapOperation(method = "baseTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Leashable;tickLeash(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Entity;)V"))
    private void vanillaPlus$bringBackFirst(ServerLevel level, Entity entity, Operation<Void> original) {
        if (UnbreakableLeads.beforeLeashTick(level, entity)) {
            original.call(level, entity);
        }
    }
}
