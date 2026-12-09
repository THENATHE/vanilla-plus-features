package com.thenathe.vanillaplus.mixin.chalk;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.thenathe.vanillaplus.chalk.Chalk;
import com.thenathe.vanillaplus.chalk.item.ChalkItems;
import com.thenathe.vanillaplus.chalk.item.ChalkVariant;
import com.thenathe.vanillaplus.chalk.mark.ChalkActions;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemStack.class)
abstract class ItemStackMixin {
    /**
     * Chalk draws where an item's own use would run: after the clicked block has had its chance to
     * react, and after vanilla's adventure-mode check. With chalk switched off it is a flower banner
     * pattern again, which does nothing when used.
     */
    @WrapOperation(method = "useOn", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/Item;useOn(Lnet/minecraft/world/item/context/UseOnContext;)Lnet/minecraft/world/InteractionResult;"))
    private InteractionResult vanillaChalk$drawWithChalk(Item item, UseOnContext context, Operation<InteractionResult> original) {
        if (!context.getLevel().isClientSide() && Chalk.enabled()) {
            ChalkVariant variant = ChalkItems.variant((ItemStack) (Object) this).orElse(null);
            if (variant != null) {
                return ChalkActions.draw(context, variant);
            }
        }
        return original.call(item, context);
    }
}
