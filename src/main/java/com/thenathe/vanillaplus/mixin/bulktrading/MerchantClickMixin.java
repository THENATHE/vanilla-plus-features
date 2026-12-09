package com.thenathe.vanillaplus.mixin.bulktrading;

import com.thenathe.vanillaplus.bulktrading.BulkTrading;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MerchantMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A shift-click on a trade's result trades until something runs out (server side only). */
@Mixin(AbstractContainerMenu.class)
public abstract class MerchantClickMixin {
    @Inject(method = "clicked", at = @At("HEAD"), cancellable = true)
    private void vanillaPlus$bulkTrade(int slotIndex, int button, ContainerInput input, Player player, CallbackInfo callback) {
        if ((Object) this instanceof MerchantMenu menu && player instanceof ServerPlayer serverPlayer
                && BulkTrading.handleClick(menu, slotIndex, input, serverPlayer)) {
            callback.cancel();
        }
    }
}
