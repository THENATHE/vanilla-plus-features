package com.thenathe.vanillaplus.mixin.protection;

import com.thenathe.vanillaplus.protection.claim.FieldFlag;
import com.thenathe.vanillaplus.protection.claim.FieldService;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin {
	@Inject(method = "addFreshEntity", at = @At("HEAD"), cancellable = true)
	private void preciousStones$preventMobSpawn(final Entity entity, final CallbackInfoReturnable<Boolean> cir) {
		ServerLevel level = (ServerLevel) (Object) this;
		if (entity instanceof Mob
			&& FieldService.effectiveField(level, entity.blockPosition(), FieldFlag.PREVENT_MOB_SPAWN) != null) {
			cir.setReturnValue(false);
		}
	}
}
