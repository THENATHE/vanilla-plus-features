package com.thenathe.vanillaplus.mixin.rulebook;

import com.thenathe.vanillaplus.rulebook.RuleBook;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A player who is kept in place for the rule book isn't taken away by the portal they stand in either. */
@Mixin(Entity.class)
public abstract class WaitingEntityMixin {
    @Inject(method = "canUsePortal", at = @At("HEAD"), cancellable = true)
    private void vanillaPlus$stayOutOfPortals(boolean ignorePassenger, CallbackInfoReturnable<Boolean> callback) {
        if ((Object) this instanceof ServerPlayer player && RuleBook.holdsStill(player)) {
            callback.setReturnValue(false);
        }
    }
}
