package com.thenathe.vanillaplus.mixin.protection;

import com.thenathe.vanillaplus.protection.ProtectionAndShops;
import com.thenathe.vanillaplus.protection.claim.FieldFlag;
import com.thenathe.vanillaplus.protection.claim.FieldService;
import com.thenathe.vanillaplus.protection.claim.ProtectionHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PistonBaseBlock.class)
public abstract class PistonBaseBlockMixin {
	@Inject(method = "isPushable", at = @At("HEAD"), cancellable = true)
	private static void preciousStones$protectPistonMovement(
		final BlockState state,
		final Level level,
		final BlockPos pos,
		final Direction movement,
		final boolean canDestroy,
		final Direction pistonDirection,
		final CallbackInfoReturnable<Boolean> cir
	) {
		if (!(level instanceof ServerLevel serverLevel)) return;
		if (ProtectionAndShops.FIELDS.atStone(FieldService.dimension(serverLevel), pos) != null
			|| !ProtectionHandler.canAutomatedChange(serverLevel, pos, FieldFlag.PREVENT_BREAK)
			|| !ProtectionHandler.canAutomatedChange(serverLevel, pos.relative(movement), FieldFlag.PREVENT_PLACE)) {
			cir.setReturnValue(false);
		}
	}
}
