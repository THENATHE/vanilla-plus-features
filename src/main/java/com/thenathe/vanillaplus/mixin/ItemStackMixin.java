package com.thenathe.vanillaplus.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.serialization.MapCodec;
import com.thenathe.vanillaplus.chalk.legacy.LegacyItemUpgrade;
import com.thenathe.vanillaplus.features.LoadedItems;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Every item stack read from a save passes through {@link LoadedItems}. */
@Mixin(ItemStack.class)
abstract class ItemStackMixin {
    @ModifyExpressionValue(method = "<clinit>", at = @At(value = "INVOKE",
            target = "Lcom/mojang/serialization/MapCodec;recursive(Ljava/lang/String;Ljava/util/function/Function;)Lcom/mojang/serialization/MapCodec;"))
    private static MapCodec<ItemStack> vanillaPlus$changeOnLoad(MapCodec<ItemStack> codec) {
        // Original Chalk items are renamed before anything decodes them, then loaded like any other item.
        return LegacyItemUpgrade.upgrading(LoadedItems.stacks(codec));
    }
}
