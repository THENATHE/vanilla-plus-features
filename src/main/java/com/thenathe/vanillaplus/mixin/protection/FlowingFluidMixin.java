package com.thenathe.vanillaplus.mixin.protection;

import com.thenathe.vanillaplus.protection.claim.FieldFlag;
import com.thenathe.vanillaplus.protection.claim.ProtectionHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FlowingFluid.class)
public abstract class FlowingFluidMixin {
	@Inject(method = "spreadTo", at = @At("HEAD"), cancellable = true)
	private void preciousStones$protectFromFlow(
		final LevelAccessor level,
		final BlockPos pos,
		final BlockState blockState,
		final Direction direction,
		final FluidState fluidState,
		final CallbackInfo ci
	) {
		if (level instanceof ServerLevel serverLevel
			&& !ProtectionHandler.canAutomatedChange(serverLevel, pos, FieldFlag.PREVENT_FLUID_FLOW)) {
			ci.cancel();
		}
	}
}
