package com.thenathe.vanillaplus.mixin;

import com.thenathe.vanillaplus.config.ServerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.world.entity.monster.Enderman$EndermanTakeBlockGoal")
public abstract class EndermanPickupMixin {
    @Inject(method = "canUse", at = @At("HEAD"), cancellable = true)
    private void vanillaPlus$preventNewPickup(CallbackInfoReturnable<Boolean> callback) {
        if (ServerConfig.get().noEndermanGrief) callback.setReturnValue(false);
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void vanillaPlus$stopPendingPickup(CallbackInfo callback) {
        if (ServerConfig.get().noEndermanGrief) callback.cancel();
    }
}
