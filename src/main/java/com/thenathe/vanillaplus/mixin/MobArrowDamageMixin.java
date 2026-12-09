package com.thenathe.vanillaplus.mixin;

import com.thenathe.vanillaplus.mobs.HarderMobs;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A skeleton's arrows don't use its attack damage, so the damage bonus an elite or a far-away skeleton carries on
 * that attribute is applied to its arrows here.
 */
@Mixin(AbstractSkeleton.class)
abstract class MobArrowDamageMixin {
    @Inject(method = "getArrow", at = @At("RETURN"))
    private void vanillaPlus$strongerArrow(ItemStack projectile, float power, @Nullable ItemStack firingWeapon,
                                          CallbackInfoReturnable<AbstractArrow> callback) {
        HarderMobs.strengthenArrow((AbstractSkeleton) (Object) this, callback.getReturnValue());
    }
}
