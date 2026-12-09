package com.thenathe.vanillaplus.mixin.protection;

import com.thenathe.vanillaplus.protection.claim.ProtectionHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.WeightedPressurePlateBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(WeightedPressurePlateBlock.class)
public abstract class WeightedPressurePlateBlockMixin {
	@Shadow @Final private int maxWeight;

	@Inject(method = "getSignalStrength", at = @At("RETURN"), cancellable = true)
	private void preciousStones$filterPlayers(
		final Level level,
		final BlockPos pos,
		final CallbackInfoReturnable<Integer> cir
	) {
		if (level instanceof ServerLevel serverLevel) {
			int count = ProtectionHandler.allowedPressurePlateEntityCount(serverLevel, pos, Entity.class);
			if (count >= 0) {
				int clamped = Math.min(count, maxWeight);
				cir.setReturnValue(clamped <= 0 ? 0 : Mth.ceil((float) clamped / (float) maxWeight * 15.0F));
			}
		}
	}
}
