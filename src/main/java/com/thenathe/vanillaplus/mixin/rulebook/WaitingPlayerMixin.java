package com.thenathe.vanillaplus.mixin.rulebook;

import com.thenathe.vanillaplus.rulebook.RuleBook;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A player who still has to answer the rule book picks nothing up, and mobs leave them alone. */
@Mixin(Player.class)
public abstract class WaitingPlayerMixin {
    /** Items, experience and arrows are all picked up by touching them. */
    @Inject(method = "touch", at = @At("HEAD"), cancellable = true)
    private void vanillaPlus$pickNothingUp(Entity entity, CallbackInfo callback) {
        if ((Object) this instanceof ServerPlayer player && RuleBook.blocksActions(player)) {
            callback.cancel();
        }
    }

    @Inject(method = "canBeSeenAsEnemy", at = @At("HEAD"), cancellable = true)
    private void vanillaPlus$notATarget(CallbackInfoReturnable<Boolean> callback) {
        if ((Object) this instanceof ServerPlayer player && RuleBook.protects(player)) {
            callback.setReturnValue(false);
        }
    }
}
