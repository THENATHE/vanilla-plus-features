package com.thenathe.vanillaplus.mixin;

import com.thenathe.vanillaplus.mobs.EliteMobs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** An elite gives more experience, under vanilla's own rules for when a mob drops any. */
@Mixin(LivingEntity.class)
abstract class EliteExperienceMixin {
    @Inject(method = "getExperienceReward", at = @At("RETURN"), cancellable = true)
    private void vanillaPlus$eliteExperience(ServerLevel level, @Nullable Entity killer, CallbackInfoReturnable<Integer> callback) {
        int experience = callback.getReturnValueI();
        int boosted = EliteMobs.experience((LivingEntity) (Object) this, experience);
        if (boosted != experience) {
            callback.setReturnValue(boosted);
        }
    }
}
