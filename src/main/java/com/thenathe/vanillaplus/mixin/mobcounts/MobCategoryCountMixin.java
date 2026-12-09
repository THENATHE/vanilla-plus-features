package com.thenathe.vanillaplus.mixin.mobcounts;

import com.thenathe.vanillaplus.mobcounts.MobCounts;
import net.minecraft.world.entity.MobCategory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The configured mob count per category. Vanilla reads this number in exactly two places, its per-player and its
 * global mob cap checks, so both follow the setting.
 */
@Mixin(MobCategory.class)
public abstract class MobCategoryCountMixin {
    @Inject(method = "getMaxInstancesPerChunk", at = @At("HEAD"), cancellable = true)
    private void vanillaPlus$configuredCount(CallbackInfoReturnable<Integer> callback) {
        if (MobCounts.active()) {
            int count = MobCounts.count((MobCategory) (Object) this);
            if (count >= 0) {
                callback.setReturnValue(count);
            }
        }
    }
}
