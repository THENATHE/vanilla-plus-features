package com.thenathe.vanillaplus.mixin.protection;

import com.thenathe.vanillaplus.protection.claim.FieldFlag;
import com.thenathe.vanillaplus.protection.claim.ProtectionHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ServerExplosion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(ServerExplosion.class)
public abstract class ServerExplosionMixin {
	@Shadow public abstract ServerLevel level();

	@Inject(method = "interactWithBlocks", at = @At("HEAD"))
	private void preciousStones$filterProtectedBlocks(final List<BlockPos> positions, final CallbackInfo ci) {
		// canAutomatedChange always rejects registered shop/lock signs, chest halves and supports,
		// independently of whether claim explosion prevention is enabled.
		positions.removeIf(pos -> !ProtectionHandler.canAutomatedChange(level(), pos, FieldFlag.PREVENT_EXPLOSIONS));
	}
}
