package com.thenathe.vanillaplus.shop;

import net.minecraft.world.item.ItemStack;

/** Chooses the offered side before the inventory engine can modify either balance. */
public final class ShopInteraction {
    private ShopInteraction() { }

    public static boolean buying(ItemStack held, ShopItems.Offer goods, ShopItems.Offer price,
            boolean rightClick, boolean byHeldItem, boolean buyOnly) {
        boolean buying = rightClick;
        if (byHeldItem) {
            if (ShopShulkers.matches(held, price.item()) && !held.isEmpty()) buying = true;
            else if (ShopShulkers.matches(held, goods.item()) && !held.isEmpty()) buying = false;
            else throw new IllegalArgumentException(buyOnly
                ? "Hold " + price.id().replace("minecraft:", "") + " in your main hand to buy " + goods.label() + "."
                : "Hold either " + goods.id().replace("minecraft:", "") + " or " + price.id().replace("minecraft:", "") + " in your main hand to trade.");
        }
        if (!buying && buyOnly) throw new IllegalArgumentException("This shop only allows buying " + goods.label() + " for " + price.label() + ".");
        return buying;
    }

    public static String instructions(boolean byHeldItem, boolean buyOnly) {
        if (byHeldItem) return buyOnly
            ? "Hold the bottom item in your main hand and click to buy the top item."
            : "Hold the item you are offering in your main hand and click to trade.";
        return buyOnly ? "Right-click to buy. Selling to shops is disabled." : "Right-click to buy; left-click to sell.";
    }
}
