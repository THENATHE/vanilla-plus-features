package com.thenathe.vanillaplus.mixin.protection;

import com.thenathe.vanillaplus.protection.claim.FieldFlag;
import com.thenathe.vanillaplus.protection.claim.ProtectionHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BucketItem.class)
public abstract class BucketItemMixin extends Item {
	protected BucketItemMixin(final Properties properties) {
		super(properties);
	}

	@Inject(method = "use", at = @At("HEAD"), cancellable = true)
	private void preciousStones$protectBucketPickup(
		final Level level,
		final Player player,
		final InteractionHand hand,
		final CallbackInfoReturnable<InteractionResult> cir
	) {
		if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) return;
		BlockHitResult hit = getPlayerPOVHitResult(level, player, ((BucketItem) (Object) this).getFluidContext());
		if (!ProtectionHandler.canBreak(serverPlayer, serverLevel, hit.getBlockPos(), true)) {
			cir.setReturnValue(InteractionResult.FAIL);
		}
	}

	@Inject(method = "emptyContents", at = @At("HEAD"), cancellable = true)
	private void preciousStones$protectBucketPlacement(
		final LivingEntity source,
		final Level level,
		final BlockPos pos,
		final BlockHitResult hitResult,
		final CallbackInfoReturnable<Boolean> cir
	) {
		if (!(level instanceof ServerLevel serverLevel)) return;
		if (source instanceof ServerPlayer player) {
			if (!ProtectionHandler.canPlace(player, serverLevel, pos, true)) cir.setReturnValue(false);
		} else if (!ProtectionHandler.canAutomatedChange(serverLevel, pos, FieldFlag.PREVENT_PLACE)) {
			cir.setReturnValue(false);
		}
	}
}
