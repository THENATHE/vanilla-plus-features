package com.thenathe.vanillaplus.mixin;

import com.thenathe.vanillaplus.portable.PortableOpening;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Turns a right-click on a shulker box or ender chest item in a slot into opening it (server side only). */
@Mixin(AbstractContainerMenu.class)
public abstract class ContainerClickMixin {
    @Inject(method = "clicked", at = @At("HEAD"), cancellable = true)
    private void vanillaPlus$openFromSlot(int slotIndex, int button, ContainerInput input, Player player, CallbackInfo callback) {
        if (player instanceof ServerPlayer serverPlayer
                && PortableOpening.interceptClick((AbstractContainerMenu) (Object) this, slotIndex, button, input, serverPlayer)) {
            callback.cancel();
        }
    }
}
