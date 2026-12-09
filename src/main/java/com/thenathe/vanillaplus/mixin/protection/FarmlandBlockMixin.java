package com.thenathe.vanillaplus.mixin.protection;

import com.thenathe.vanillaplus.protection.claim.FieldFlag;
import com.thenathe.vanillaplus.protection.claim.ProtectionHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FarmlandBlock.class)
public abstract class FarmlandBlockMixin {
	@Inject(method = "turnToBaseBlock", at = @At("HEAD"), cancellable = true)
	private void preciousStones$protectCrops(
		final Entity entity,
		final BlockState state,
		final Level level,
		final BlockPos pos,
		final CallbackInfo ci
	) {
		if (!(level instanceof ServerLevel serverLevel)) return;
		if (entity instanceof ServerPlayer player) {
			if (!ProtectionHandler.canBreak(player, serverLevel, pos, false)) ci.cancel();
		} else if (!ProtectionHandler.canAutomatedChange(serverLevel, pos, FieldFlag.PREVENT_BREAK)) {
			ci.cancel();
		}
	}
}
