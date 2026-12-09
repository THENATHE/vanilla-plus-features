package com.thenathe.vanillaplus.mixin.protection;

import com.thenathe.vanillaplus.protection.claim.ProtectionHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BasePressurePlateBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BasePressurePlateBlock.class)
public abstract class BasePressurePlateBlockMixin {
	@Inject(method = "entityInside", at = @At("HEAD"), cancellable = true)
	private void preciousStones$denyPlayerStep(
		final BlockState state,
		final Level level,
		final BlockPos pos,
		final Entity entity,
		final InsideBlockEffectApplier effectApplier,
		final boolean touching,
		final CallbackInfo ci
	) {
		if (level instanceof ServerLevel serverLevel && entity instanceof ServerPlayer player
			&& !ProtectionHandler.canPlayerUsePressurePlate(player, serverLevel, pos, true)) {
			ci.cancel();
		}
	}
}
