package com.thenathe.vanillaplus.mixin.protection;

import com.thenathe.vanillaplus.shop.ShopLifecycle;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Carries the real actor through synchronous chest/sign/support destruction cascades. */
@Mixin(ServerPlayerGameMode.class)
public abstract class ServerPlayerGameModeShopMixin {
    @Shadow @Final protected ServerPlayer player;

    @Inject(method = "destroyBlock", at = @At("HEAD"))
    private void preciousStones$beginShopBreak(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        ShopLifecycle.beginPlayerBreak(player);
    }

    @Inject(method = "destroyBlock", at = @At("RETURN"))
    private void preciousStones$finishShopBreak(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        ShopLifecycle.endPlayerBreak();
    }
}
