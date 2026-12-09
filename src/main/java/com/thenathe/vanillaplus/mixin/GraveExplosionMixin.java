package com.thenathe.vanillaplus.mixin;

import com.thenathe.vanillaplus.graves.Graves;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Explosions pass over graves: no block drop, no removal. */
@Mixin(BlockBehaviour.BlockStateBase.class)
abstract class GraveExplosionMixin {
    @Inject(method = "onExplosionHit", at = @At("HEAD"), cancellable = true)
    private void vanillaPlus$spareGraves(ServerLevel level, BlockPos pos, Explosion explosion,
                                         BiConsumer<ItemStack, BlockPos> onHit, CallbackInfo callback) {
        if (Graves.isProtected(level, pos)) {
            callback.cancel();
        }
    }
}
