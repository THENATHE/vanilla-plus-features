package com.thenathe.vanillaplus.mixin.protection;

import com.thenathe.vanillaplus.protection.config.FieldDefinition;
import com.thenathe.vanillaplus.shop.ShopService;
import net.minecraft.world.level.block.ChestBlock;
import com.thenathe.vanillaplus.protection.ProtectionAndShops;
import com.thenathe.vanillaplus.protection.field.OwnedBlock;
import com.thenathe.vanillaplus.protection.claim.FieldService;
import com.thenathe.vanillaplus.protection.claim.ProtectionHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockItem.class)
public abstract class BlockItemMixin {
	private static final ThreadLocal<PendingField> PRECIOUSSTONES_PENDING = new ThreadLocal<>();
	private static final ThreadLocal<PendingOwnedBlock> PRECIOUSSTONES_PENDING_OWNED = new ThreadLocal<>();

	@Inject(method = "place", at = @At("HEAD"), cancellable = true)
	private void preciousStones$beforePlace(
		final BlockPlaceContext context,
		final CallbackInfoReturnable<InteractionResult> cir
	) {
		PRECIOUSSTONES_PENDING.remove();
		PRECIOUSSTONES_PENDING_OWNED.remove();
		if (!(context.getLevel() instanceof ServerLevel level) || !(context.getPlayer() instanceof ServerPlayer player)) return;
		BlockPos pos = context.getClickedPos();
		if (((BlockItem) (Object) this).getBlock() instanceof ChestBlock && !ShopService.canPlaceChest(player, level, pos)) {
			cir.setReturnValue(InteractionResult.FAIL);
			return;
		}
		FieldDefinition definition = FieldService.activationDefinition(player, context.getItemInHand());
		if (definition == null) {
			if (!ProtectionHandler.canPlace(player, level, pos, true)) {
				cir.setReturnValue(InteractionResult.FAIL);
				return;
			}
			if (ProtectionAndShops.protectionEnabled() && ProtectionAndShops.CONFIG.isUnbreakable(((BlockItem) (Object) this).getBlock())) {
				PRECIOUSSTONES_PENDING_OWNED.set(new PendingOwnedBlock(player, level, pos));
			}
			return;
		}
		FieldService.CreationCheck check = FieldService.checkCreation(player, level, pos, definition);
		if (!check.allowed()) {
			FieldService.notifyDeniedCreation(player, check);
			cir.setReturnValue(InteractionResult.FAIL);
			return;
		}
		PRECIOUSSTONES_PENDING.set(new PendingField(player, level, pos, check));
	}

	@Inject(method = "place", at = @At("RETURN"))
	private void preciousStones$afterPlace(
		final BlockPlaceContext context,
		final CallbackInfoReturnable<InteractionResult> cir
	) {
		PendingField pending = PRECIOUSSTONES_PENDING.get();
		PendingOwnedBlock pendingOwned = PRECIOUSSTONES_PENDING_OWNED.get();
		PRECIOUSSTONES_PENDING.remove();
		PRECIOUSSTONES_PENDING_OWNED.remove();
		if (!cir.getReturnValue().consumesAction()) return;
		if (pending != null && pending.level.getBlockState(pending.pos).is(((BlockItem) (Object) this).getBlock())) {
			FieldService.commit(pending.player, pending.check);
		} else if (pendingOwned != null && pendingOwned.level.getBlockState(pendingOwned.pos).is(((BlockItem) (Object) this).getBlock())) {
			ProtectionAndShops.FIELDS.addOwnedBlock(new OwnedBlock(
				FieldService.dimension(pendingOwned.level), pendingOwned.pos,
				BuiltInRegistries.BLOCK.getKey(((BlockItem) (Object) this).getBlock()).toString(),
				pendingOwned.player.getUUID(), pendingOwned.player.getGameProfile().name()
			));
		}
	}

	private record PendingField(
		ServerPlayer player,
		ServerLevel level,
		BlockPos pos,
		FieldService.CreationCheck check
	) {
	}

	private record PendingOwnedBlock(ServerPlayer player, ServerLevel level, BlockPos pos) {
	}
}
