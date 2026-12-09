package com.thenathe.vanillaplus.mixin.bulktrading;

import com.thenathe.vanillaplus.bulktrading.BulkTrading;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class TradeHintCreativeMixin {
    /** A creative client sends whole items back; take off a bulk-trading hint it was shown on a trade result. */
    @ModifyVariable(method = "handleSetCreativeModeSlot", at = @At("STORE"), ordinal = 0)
    private ItemStack vanillaPlus$stripTradeHint(ItemStack stack) {
        return BulkTrading.stripHint(stack);
    }
}
