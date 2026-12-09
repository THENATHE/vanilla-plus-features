package com.thenathe.vanillaplus.mixin.bulktrading;

import com.thenathe.vanillaplus.bulktrading.BulkTrading;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.trading.MerchantOffers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Sends trade screens offers whose results carry the bulk-trading hint (see {@link BulkTrading#withHints}). */
@Mixin(ServerPlayer.class)
public abstract class MerchantOffersHintMixin {
    @ModifyVariable(method = "sendMerchantOffers", at = @At("HEAD"), argsOnly = true)
    private MerchantOffers vanillaPlus$hintOffers(MerchantOffers offers) {
        return BulkTrading.withHints(offers);
    }
}
