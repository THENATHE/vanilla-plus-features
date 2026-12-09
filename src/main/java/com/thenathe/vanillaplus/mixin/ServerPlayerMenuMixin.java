package com.thenathe.vanillaplus.mixin;

import com.thenathe.vanillaplus.portable.HintingSynchronizer;
import com.thenathe.vanillaplus.portable.PortableOpening;
import java.util.OptionalInt;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.inventory.ContainerSynchronizer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMenuMixin {
    /** Remembers which provider opened each menu, so a chest can be reopened after a box opened from it closes. */
    @Inject(method = "openMenu", at = @At("RETURN"))
    private void vanillaPlus$rememberProvider(MenuProvider provider, CallbackInfoReturnable<OptionalInt> callback) {
        OptionalInt containerId = callback.getReturnValue();
        if (provider != null && containerId.isPresent()) {
            PortableOpening.rememberProvider((ServerPlayer) (Object) this, provider, containerId.getAsInt());
        }
    }

    /** Adds the "Right-click to open" hint to items shown to players without the mod. */
    @ModifyArg(method = "initMenu", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/inventory/AbstractContainerMenu;setSynchronizer(Lnet/minecraft/world/inventory/ContainerSynchronizer;)V"))
    private ContainerSynchronizer vanillaPlus$hintingSynchronizer(ContainerSynchronizer original) {
        return new HintingSynchronizer((ServerPlayer) (Object) this, original);
    }
}
