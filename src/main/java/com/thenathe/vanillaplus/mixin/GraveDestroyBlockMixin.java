package com.thenathe.vanillaplus.mixin;

import com.thenathe.vanillaplus.graves.Graves;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Withers and mods that destroy blocks with drops: a grave would drop a wall item before refusing to go. */
@Mixin(Level.class)
abstract class GraveDestroyBlockMixin {
    @Inject(method = "destroyBlock(Lnet/minecraft/core/BlockPos;ZLnet/minecraft/world/entity/Entity;I)Z", at = @At("HEAD"), cancellable = true)
    private void vanillaPlus$spareGraves(BlockPos pos, boolean dropResources, Entity breaker, int updateLimit,
                                         CallbackInfoReturnable<Boolean> callback) {
        if (Graves.isProtected((Level) (Object) this, pos)) {
            callback.setReturnValue(false);
        }
    }
}
