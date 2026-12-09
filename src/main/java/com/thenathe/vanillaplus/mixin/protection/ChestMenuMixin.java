package com.thenathe.vanillaplus.mixin.protection;
import com.thenathe.vanillaplus.shop.ShopService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(ChestMenu.class)
public abstract class ChestMenuMixin {
    @Inject(method = "stillValid", at = @At("HEAD"), cancellable = true)
    private void preciousStones$validateLock(Player player, CallbackInfoReturnable<Boolean> cir) {
        if (player instanceof ServerPlayer sp && !ShopService.canUseContainer(sp, ((ChestMenu) (Object) this).getContainer()))
            cir.setReturnValue(false);
    }
}
