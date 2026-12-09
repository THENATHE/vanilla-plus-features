package com.thenathe.vanillaplus.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.thenathe.vanillaplus.features.UnbreakableLeads;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.FireworkRocketItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Vanilla cuts every leash a gliding player holds when they boost with a firework rocket. */
@Mixin(FireworkRocketItem.class)
abstract class FireworkLeashMixin {
    @WrapOperation(method = "use", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;dropAllLeashConnections(Lnet/minecraft/world/entity/player/Player;)Z"))
    private boolean vanillaPlus$keepLeashes(Player player, Player cutter, Operation<Boolean> original) {
        return !UnbreakableLeads.keepsLeashesOnBoost() && original.call(player, cutter);
    }
}
