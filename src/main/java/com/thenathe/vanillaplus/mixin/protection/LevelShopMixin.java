package com.thenathe.vanillaplus.mixin.protection;

import com.thenathe.vanillaplus.shop.ShopService;
import com.thenathe.vanillaplus.shop.ShopLifecycle;
import com.thenathe.vanillaplus.shop.ShopClusters;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Level.class)
public abstract class LevelShopMixin {
    @Inject(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z", at = @At("HEAD"), cancellable = true)
    private void preciousStones$captureShopChange(BlockPos pos, BlockState state, int flags, int recursion,
            CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof ServerLevel level) {
            if (!ShopClusters.canSetChest(level, pos, state)) { cir.setReturnValue(false); return; }
            ShopLifecycle.beforeBlockChange(level, pos, state);
        }
    }

    @Inject(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z", at = @At("RETURN"))
    private void preciousStones$finishShopChange(BlockPos pos, BlockState state, int flags, int recursion,
            CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof ServerLevel) ShopLifecycle.afterBlockChange(cir.getReturnValueZ());
    }

    @Inject(method = "destroyBlock", at = @At("HEAD"), cancellable = true)
    private void preciousStones$preventIndirectShopDestruction(BlockPos pos, boolean drop, Entity entity, int recursion,
            CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof ServerLevel level && ShopService.isProtected(level, pos)) {
            // Vanilla removes detached signs through destroyBlock with no actor. Once the support
            // is actually gone, permit that cleanup; otherwise a broken double-chest half leaves
            // a floating sign whose old members still grant access to the surviving half.
            if (entity == null && level.getBlockEntity(pos) instanceof SignBlockEntity
                && !level.getBlockState(pos).canSurvive(level, pos)) return;
            if (!(entity instanceof ServerPlayer player) || !ShopService.canBreak(player, level, pos, false))
                cir.setReturnValue(false);
        }
    }
}
