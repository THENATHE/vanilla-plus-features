package com.thenathe.vanillaplus.bulktrading;

import com.thenathe.vanillaplus.config.ServerConfig;
import com.thenathe.vanillaplus.mixin.bulktrading.MerchantMenuAccessor;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MerchantContainer;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

/**
 * Shift-clicking a trade's result keeps trading until the payment, the stock or the room in the inventory runs out.
 *
 * <p>Vanilla's own shift-click already repeats the trade while the two payment slots hold enough, then stops. This
 * adds only the refill: when the payment slots run dry, they are filled again from the inventory, the way choosing
 * the trade from the list fills them, and trading carries on, all inside the one click. Every single trade still
 * goes through vanilla's own result slot, so stock, prices, experience, levelling, statistics and advancements come
 * out exactly as if each trade had been clicked by hand.
 */
public final class BulkTrading {
    static final int PAYMENT_A = 0;
    static final int PAYMENT_B = 1;
    static final int RESULT = 2;
    /** The player's inventory and hotbar in the merchant menu. */
    static final int INVENTORY_START = 3;
    static final int INVENTORY_END = 39;
    /** A safety net for datapack trades with huge stock; vanilla's own offers run out far sooner. */
    static final int MAX_TRADES_PER_RUN = 1000;

    private static final Component HINT = Component.translatableWithFallback("vanilla_plus_features.bulk_trading.hint",
                    "Shift-click to trade until it runs out")
            .withStyle(style -> style.withColor(ChatFormatting.GRAY).withItalic(false));

    private BulkTrading() {
    }

    /**
     * Takes over a shift-click on a trade's result when bulk trading applies to it. Returns false to leave the click
     * to vanilla: anything but a shift-click on the result, nothing to trade yet, or a result the settings skip.
     */
    public static boolean handleClick(MerchantMenu menu, int slotIndex, ContainerInput input, ServerPlayer player) {
        ServerConfig config = ServerConfig.get();
        if (!config.bulkTrading || input != ContainerInput.QUICK_MOVE || slotIndex != RESULT) {
            return false;
        }
        Slot result = menu.getSlot(RESULT);
        MerchantContainer payment = ((MerchantMenuAccessor) menu).vanillaPlus$tradeContainer();
        MerchantOffer offer = payment.getActiveOffer();
        if (offer == null || !result.hasItem() || !result.mayPickup(player) || skips(result.getItem(), config)) {
            return false;
        }
        run(menu, payment, offer, player, config);
        return true;
    }

    private static void run(MerchantMenu menu, MerchantContainer payment, MerchantOffer offer, ServerPlayer player, ServerConfig config) {
        Slot result = menu.getSlot(RESULT);
        Merchant merchant = ((MerchantMenuAccessor) menu).vanillaPlus$trader();
        ItemStack firstResult = result.getItem().copy();
        int startingPrice = offer.getCostA().getCount();
        int startingLevel = merchantLevel(merchant);

        for (int trades = 0; trades < MAX_TRADES_PER_RUN; trades++) {
            if (!result.mayPickup(player) && !refill(menu, payment, offer, config.bulkTradeExactPayment)) {
                return;
            }
            if (payment.getActiveOffer() != offer || !result.mayPickup(player)
                    || !ItemStack.isSameItemSameComponents(result.getItem(), firstResult)
                    || !fitsWhole(menu, result.getItem())) {
                return;
            }
            // Exactly what one round of vanilla's own shift-click loop does for a single trade.
            if (menu.quickMoveStack(player, RESULT).isEmpty()) {
                return;
            }
            if (offer.isOutOfStock()
                    || config.bulkTradeStopOnPriceRise && offer.getCostA().getCount() > startingPrice
                    || config.bulkTradeStopOnLevelUp && merchantLevel(merchant) != startingLevel) {
                return;
            }
        }
    }

    static boolean skips(ItemStack result, ServerConfig config) {
        return config.bulkTradeSkipDamageable && result.isDamageableItem()
                || config.bulkTradeSkipUnstackable && result.getMaxStackSize() == 1;
    }

    private static int merchantLevel(Merchant merchant) {
        return merchant instanceof Villager villager ? villager.getVillagerData().level() : 0;
    }

    /**
     * Fills the payment slots again from the inventory. Gives up, changing nothing, unless both slots are empty or
     * already hold this trade's own payment in the usual order (the first price in the first slot).
     */
    private static boolean refill(MerchantMenu menu, MerchantContainer payment, MerchantOffer offer, boolean exact) {
        ItemCost costA = offer.getItemCostA();
        ItemCost costB = offer.getItemCostB().orElse(null);
        ItemStack inA = payment.getItem(PAYMENT_A);
        ItemStack inB = payment.getItem(PAYMENT_B);
        if (!inA.isEmpty() && !pays(inA, costA, exact)) {
            return false;
        }
        if (!inB.isEmpty() && (costB == null || !pays(inB, costB, exact))) {
            return false;
        }
        moveFromInventory(menu, payment, PAYMENT_A, costA, exact);
        if (costB != null) {
            moveFromInventory(menu, payment, PAYMENT_B, costB, exact);
        }
        return true;
    }

    /**
     * Whether {@code stack} may pay {@code cost}. Exact payment takes only items identical to the price itself, so
     * renamed or otherwise marked items that share its base item are never spent. Otherwise vanilla's own rule.
     */
    static boolean pays(ItemStack stack, ItemCost cost, boolean exact) {
        return exact ? ItemStack.isSameItemSameComponents(stack, cost.itemStack()) : cost.test(stack);
    }

    /** Vanilla's own payment fill when a trade is chosen from the list, with the payment rule above. */
    private static void moveFromInventory(MerchantMenu menu, MerchantContainer payment, int paymentSlot, ItemCost cost, boolean exact) {
        for (int index = INVENTORY_START; index < INVENTORY_END; index++) {
            ItemStack carried = menu.getSlot(index).getItem();
            if (carried.isEmpty() || !pays(carried, cost, exact)) {
                continue;
            }
            ItemStack current = payment.getItem(paymentSlot);
            if (current.isEmpty() || ItemStack.isSameItemSameComponents(carried, current)) {
                int maxStackSize = carried.getMaxStackSize();
                int moved = Math.min(maxStackSize - current.getCount(), carried.getCount());
                ItemStack filled = carried.copyWithCount(current.getCount() + moved);
                carried.shrink(moved);
                payment.setItem(paymentSlot, filled);
                if (filled.getCount() >= maxStackSize) {
                    return;
                }
            }
        }
    }

    /**
     * Whether the whole result fits in the inventory. Vanilla trades even when only part of it fits and replaces the
     * rest with the next result, so a run stops before such a trade instead.
     */
    private static boolean fitsWhole(MerchantMenu menu, ItemStack result) {
        int room = 0;
        for (int index = INVENTORY_START; index < INVENTORY_END && room < result.getCount(); index++) {
            Slot slot = menu.getSlot(index);
            ItemStack held = slot.getItem();
            int limit = slot.getMaxStackSize(result);
            if (held.isEmpty()) {
                room += limit;
            } else if (ItemStack.isSameItemSameComponents(held, result)) {
                room += Math.max(0, limit - held.getCount());
            }
        }
        return room >= result.getCount();
    }

    /**
     * The offers as a player's trade screen gets them: every result bulk trading applies to carries the "Shift-click
     * to trade until it runs out" line. Only these copies change; the villager's own offers and the items traded
     * never carry it. The hint has to travel with the offers, because the client works out the result slot from them
     * itself and replaces whatever the server puts there.
     */
    public static MerchantOffers withHints(MerchantOffers offers) {
        ServerConfig config = ServerConfig.get();
        if (!config.bulkTrading || !config.bulkTradeHint) {
            return offers;
        }
        MerchantOffers shown = new MerchantOffers();
        for (MerchantOffer offer : offers) {
            MerchantOffer copy = offer.copy();
            ItemStack result = copy.getResult();
            if (!result.isEmpty() && !skips(result, config)) {
                result.set(DataComponents.LORE, result.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).withLineAdded(HINT));
            }
            shown.add(copy);
        }
        return shown;
    }

    /** Takes the hint off an item a creative-mode client sent back, restoring it exactly as it was. */
    public static ItemStack stripHint(ItemStack stack) {
        ItemLore lore = stack.get(DataComponents.LORE);
        if (lore == null || !lore.lines().contains(HINT)) {
            return stack;
        }
        List<Component> lines = new ArrayList<>(lore.lines());
        lines.removeIf(HINT::equals);
        ItemStack restored = stack.copy();
        // The hint was the only line, so the item goes back to its default lore (or none, for an item without one).
        if (lines.isEmpty()) {
            ItemLore original = restored.getPrototype().get(DataComponents.LORE);
            if (original != null) {
                restored.set(DataComponents.LORE, original);
            } else {
                restored.remove(DataComponents.LORE);
            }
        } else {
            restored.set(DataComponents.LORE, new ItemLore(lines));
        }
        return restored;
    }
}
