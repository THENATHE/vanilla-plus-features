package com.thenathe.vanillaplus.mixin;

import com.thenathe.vanillaplus.features.AnvilOperations;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Lets diamonds repair anything that repairs with netherite ingots. */
@Mixin(ItemStack.class)
public abstract class ItemStackRepairMixin {
    @Inject(method = "isValidRepairItem", at = @At("RETURN"), cancellable = true)
    private void vanillaPlus$acceptDiamonds(ItemStack repairItem, CallbackInfoReturnable<Boolean> callback) {
        if (!callback.getReturnValueZ() && AnvilOperations.acceptsDiamondRepair((ItemStack) (Object) this, repairItem)) {
            callback.setReturnValue(true);
        }
    }
}
