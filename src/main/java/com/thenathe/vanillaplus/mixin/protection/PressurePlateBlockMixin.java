package com.thenathe.vanillaplus.mixin.protection;

import com.thenathe.vanillaplus.protection.claim.ProtectionHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.PressurePlateBlock;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PressurePlateBlock.class)
public abstract class PressurePlateBlockMixin {
	@Inject(method = "getSignalStrength", at = @At("RETURN"), cancellable = true)
	private void preciousStones$filterPlayers(
		final Level level,
		final BlockPos pos,
		final CallbackInfoReturnable<Integer> cir
	) {
		if (level instanceof ServerLevel serverLevel) {
			BlockSetType type = ((BasePressurePlateBlockAccessor) (Object) this).preciousStones$getType();
			int count = type.pressurePlateSensitivity() == BlockSetType.PressurePlateSensitivity.EVERYTHING
				? ProtectionHandler.allowedPressurePlateEntityCount(serverLevel, pos, Entity.class)
				: ProtectionHandler.allowedPressurePlateEntityCount(serverLevel, pos, LivingEntity.class);
			if (count >= 0) cir.setReturnValue(count > 0 ? 15 : 0);
		}
	}
}
