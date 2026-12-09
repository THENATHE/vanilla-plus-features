package com.thenathe.vanillaplus.mixin.protection;

import com.thenathe.vanillaplus.protection.claim.ProtectionHandler;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HasCustomInventoryScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerImplMixin {
	@Shadow public ServerPlayer player;

	@Inject(method = "handlePlayerCommand", at = @At("HEAD"), cancellable = true)
	private void preciousStones$protectMountedStorage(
		final ServerboundPlayerCommandPacket packet,
		final CallbackInfo ci
	) {
		if (packet.getAction() != ServerboundPlayerCommandPacket.Action.OPEN_INVENTORY) return;
		Entity vehicle = player.getVehicle();
		if (vehicle instanceof HasCustomInventoryScreen
			&& !ProtectionHandler.canOpenEntityStorage(player, vehicle, true)) {
			ci.cancel();
		}
	}
}
