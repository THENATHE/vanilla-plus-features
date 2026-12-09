package com.thenathe.vanillaplus.mixin;

import com.thenathe.vanillaplus.graves.Graves;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Puts a dying player's items into a grave just before vanilla drops them, after Curse of Vanishing has run. */
@Mixin(Player.class)
abstract class GraveDeathDropsMixin {
    @Inject(method = "dropEquipment", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Inventory;dropAll()V"))
    private void vanillaPlus$keepInGrave(ServerLevel level, CallbackInfo callback) {
        if ((Object) this instanceof ServerPlayer player) {
            Graves.keepDeathDrops(player, level);
        }
    }
}
