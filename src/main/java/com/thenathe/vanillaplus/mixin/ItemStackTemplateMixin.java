package com.thenathe.vanillaplus.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.serialization.MapCodec;
import com.thenathe.vanillaplus.chalk.legacy.LegacyItemUpgrade;
import com.thenathe.vanillaplus.features.LoadedItems;
import net.minecraft.world.item.ItemStackTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Bundles and container items store their contents as templates; those pass through {@link LoadedItems} too. */
@Mixin(ItemStackTemplate.class)
abstract class ItemStackTemplateMixin {
    @ModifyExpressionValue(method = "<clinit>", at = @At(value = "INVOKE",
            target = "Lcom/mojang/serialization/codecs/RecordCodecBuilder;mapCodec(Ljava/util/function/Function;)Lcom/mojang/serialization/MapCodec;"))
    private static MapCodec<ItemStackTemplate> vanillaPlus$changeOnLoad(MapCodec<ItemStackTemplate> codec) {
        // Original Chalk items are renamed before anything decodes them, then loaded like any other item.
        return LegacyItemUpgrade.upgrading(LoadedItems.templates(codec));
    }
}
