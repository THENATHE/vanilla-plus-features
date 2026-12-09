package com.thenathe.vanillaplus.mixin.protection;

import com.thenathe.vanillaplus.protection.command.HelpDialogs;
import net.minecraft.network.protocol.common.ServerboundCustomClickActionPacket;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerCommonPacketListenerImpl.class)
public abstract class ServerCommonHelpMixin {
    @Inject(method = "handleCustomClickAction", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/MinecraftServer;handleCustomClickAction(Lnet/minecraft/resources/Identifier;Ljava/util/Optional;)V"), cancellable = true)
    private void preciousStones$helpNavigation(ServerboundCustomClickActionPacket packet, CallbackInfo ci) {
        // This point follows vanilla's thread check. Configuration-phase listeners have no player.
        if ((Object) this instanceof ServerGamePacketListenerImpl listener
            && packet.id().getNamespace().equals("preciousstones") && packet.id().getPath().startsWith("help/")) {
            if (packet.payload().isEmpty()) HelpDialogs.handle(listener.player, packet.id());
            ci.cancel();
        }
    }
}
