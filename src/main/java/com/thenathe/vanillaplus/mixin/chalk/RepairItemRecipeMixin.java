package com.thenathe.vanillaplus.mixin.chalk;

import com.thenathe.vanillaplus.chalk.Chalk;
import com.thenathe.vanillaplus.chalk.item.ChalkItems;
import com.thenathe.vanillaplus.chalk.item.ChalkVariant;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RepairItemRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Objects;

/**
 * Two worn sticks of the same chalk can be combined in a crafting grid, as with Chalk. Vanilla's repair
 * recipe builds a fresh stack of the base item, so the result gets its chalk identity back here, and
 * sticks of different colors don't combine. With chalk switched off no chalk combines, since the
 * result would lose what makes it chalk.
 */
@Mixin(RepairItemRecipe.class)
abstract class RepairItemRecipeMixin {
    @Inject(method = "canCombine", at = @At("RETURN"), cancellable = true)
    private static void vanillaChalk$sameChalkOnly(ItemStack first, ItemStack second, CallbackInfoReturnable<Boolean> callback) {
        if (!callback.getReturnValueZ()) {
            return;
        }
        if (!Chalk.enabled() && (ChalkItems.isChalk(first) || ChalkItems.isChalk(second))) {
            callback.setReturnValue(false);
            return;
        }
        ChalkVariant firstVariant = ChalkItems.variant(first).orElse(null);
        ChalkVariant secondVariant = ChalkItems.variant(second).orElse(null);
        if (!Objects.equals(firstVariant, secondVariant)) {
            callback.setReturnValue(false);
        }
    }

    @Inject(method = "assemble", at = @At("RETURN"))
    private void vanillaChalk$keepChalk(CraftingInput input, CallbackInfoReturnable<ItemStack> callback) {
        ItemStack result = callback.getReturnValue();
        if (result.isEmpty()) {
            return;
        }
        for (ItemStack stack : input.items()) {
            ChalkItems.variant(stack).ifPresent(variant -> ChalkItems.applyVariant(result, variant));
        }
    }
}
