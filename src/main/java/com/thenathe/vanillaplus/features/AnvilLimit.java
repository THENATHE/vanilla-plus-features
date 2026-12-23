package com.thenathe.vanillaplus.features;

import com.google.gson.JsonParser;
import com.thenathe.vanillaplus.config.ServerConfig;
import com.thenathe.vanillaplus.network.AnvilPricesPayload;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

/**
 * Vanilla's anvil gives nothing from 40 levels on, except in creative. Without that limit the price is simply what it
 * comes to, and has to be paid in full.
 *
 * <p>The game also uses the limit to refuse an enchantment for a whole stack of items, by setting the price to 40. That
 * refusal stays, or one book would enchant all of them.
 */
public final class AnvilLimit {
    /** The first price vanilla's anvil refuses, and its screen calls "Too Expensive!". */
    public static final int VANILLA_LIMIT = 40;

    // On a client, whether the connected server lifts the limit. Without the mod's client side nothing asks.
    private static BooleanSupplier liftedByServer = () -> false;

    private AnvilLimit() {
    }

    public static void setLiftedByServer(BooleanSupplier supplier) {
        liftedByServer = supplier;
    }

    /** Whether {@code player}'s anvil should give a result for {@code input} at any price. */
    public static boolean isLifted(Player player, ItemStack input) {
        if (input.getCount() > 1) {
            return false;
        }
        return player.level().isClientSide() ? liftedByServer.getAsBoolean() : TemperTakeover.Feature.NO_ANVIL_LIMIT.isActive();
    }

    /** Whether the server that sent these settings lifts the limit; versions before 1.3.3 don't have the setting. */
    public static boolean isLiftedBy(ServerConfig settings, String json, Set<TemperTakeover.Feature> leftToTemper) {
        return JsonParser.parseString(json).getAsJsonObject().has("noAnvilLimit")
                && TemperTakeover.Feature.NO_ANVIL_LIMIT.isActive(settings, leftToTemper);
    }

    /**
     * The price as a client should hold it. It arrives as 16 bits, so one above 32,767 comes out wrong; the client has
     * worked the price out as well, and keeps its own if that is what the server's was cut down from.
     */
    public static int receivedPrice(int received, int calculated) {
        return (short) calculated == (short) received ? calculated : received;
    }

    /**
     * The price of the anvil's result if the player's screen says "Too Expensive!" in its place, as it does from 40 levels
     * on without the mod or with one from before 1.3.3; otherwise 0.
     */
    public static int unseenPrice(ServerPlayer player, AbstractContainerMenu menu) {
        if (!(menu instanceof AnvilMenu anvil) || anvil.getCost() < VANILLA_LIMIT || !anvil.getSlot(AnvilMenu.RESULT_SLOT).hasItem()
                || player.hasInfiniteMaterials() || !TemperTakeover.Feature.NO_ANVIL_LIMIT.isActive()
                || player.connection == null || ServerPlayNetworking.canSend(player, AnvilPricesPayload.TYPE)) {
            return 0;
        }
        return anvil.getCost();
    }

    /**
     * The item in menu slot {@code slotIndex} as shown to such a player: an anvil's result as a copy with the price in its
     * description. It is never on the item the player takes.
     */
    public static ItemStack forDisplay(ServerPlayer player, AbstractContainerMenu menu, int slotIndex, ItemStack shown) {
        int price = slotIndex == AnvilMenu.RESULT_SLOT && !shown.isEmpty() ? unseenPrice(player, menu) : 0;
        return price == 0 ? shown : withPrice(shown, price);
    }

    public static List<ItemStack> forDisplay(ServerPlayer player, AbstractContainerMenu menu, List<ItemStack> shown) {
        if (unseenPrice(player, menu) == 0) {
            return shown;
        }
        List<ItemStack> priced = new ArrayList<>(shown);
        priced.set(AnvilMenu.RESULT_SLOT, forDisplay(player, menu, AnvilMenu.RESULT_SLOT, shown.get(AnvilMenu.RESULT_SLOT)));
        return priced;
    }

    static ItemStack withPrice(ItemStack result, int price) {
        // The game's own text, so every client shows it in its own language.
        Component line = Component.translatable("container.repair.cost", price)
                .withStyle(style -> style.withColor(ChatFormatting.YELLOW).withItalic(false));
        ItemStack priced = result.copy();
        List<Component> lines = new ArrayList<>(priced.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines());
        if (lines.size() == ItemLore.MAX_LINES) {
            lines.removeLast();
        }
        lines.add(line);
        priced.set(DataComponents.LORE, new ItemLore(lines));
        return priced;
    }
}
