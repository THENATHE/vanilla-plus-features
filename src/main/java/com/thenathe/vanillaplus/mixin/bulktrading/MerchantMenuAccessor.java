package com.thenathe.vanillaplus.mixin.bulktrading;

import net.minecraft.world.inventory.MerchantContainer;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.trading.Merchant;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(MerchantMenu.class)
public interface MerchantMenuAccessor {
    @Accessor("tradeContainer")
    MerchantContainer vanillaPlus$tradeContainer();

    @Accessor("trader")
    Merchant vanillaPlus$trader();
}
