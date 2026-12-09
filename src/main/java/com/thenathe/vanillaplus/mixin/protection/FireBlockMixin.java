package com.thenathe.vanillaplus.mixin.protection;

import com.thenathe.vanillaplus.protection.claim.FieldFlag;
import com.thenathe.vanillaplus.protection.claim.ProtectionHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FireBlock.class)
public abstract class FireBlockMixin {
	@Inject(method = "checkBurnOut", at = @At("HEAD"), cancellable = true)
	private void preciousStones$protectBurnTarget(
		final Level level,
		final BlockPos pos,
		final int chance,
		final RandomSource random,
		final int age,
		final CallbackInfo ci
	) {
		if (level instanceof ServerLevel serverLevel
			&& !ProtectionHandler.canAutomatedChange(serverLevel, pos, FieldFlag.PREVENT_FIRE)) {
			ci.cancel();
		}
	}

	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void preciousStones$removeProtectedFire(
		final BlockState state,
		final ServerLevel level,
		final BlockPos pos,
		final RandomSource random,
		final CallbackInfo ci
	) {
		if (!ProtectionHandler.canAutomatedChange(level, pos, FieldFlag.PREVENT_FIRE)) {
			level.removeBlock(pos, false);
			ci.cancel();
		}
	}
}
