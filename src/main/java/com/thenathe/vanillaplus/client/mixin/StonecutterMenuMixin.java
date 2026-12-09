package com.thenathe.vanillaplus.client.mixin;

import com.thenathe.vanillaplus.client.stonecutter.RoomyStonecutter;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.StonecutterMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Remembers a recipe the moment it is chosen on this client. Choosing one doesn't count as a change of the
 * stonecutter's contents, so with a single item cut the screen would otherwise never see the choice.
 */
@Mixin(StonecutterMenu.class)
abstract class StonecutterMenuMixin {
    @Inject(method = "clickMenuButton", at = @At("RETURN"))
    private void vanillaPlus$rememberChosenRecipe(Player player, int button, CallbackInfoReturnable<Boolean> callback) {
        if (callback.getReturnValueZ() && player.level().isClientSide()) {
            RoomyStonecutter.containerChanged((StonecutterMenu) (Object) this);
        }
    }
}
