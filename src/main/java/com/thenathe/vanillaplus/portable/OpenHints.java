package com.thenathe.vanillaplus.portable;

import com.thenathe.vanillaplus.config.ServerConfig;
import com.thenathe.vanillaplus.network.OpenedItemPayload;
import com.thenathe.vanillaplus.network.ReturnToInventoryPayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

/**
 * The "Right-click to open" line for players without the mod. It is added only to the copies of items sent to
 * those players' screens and taken off again if a creative-mode client sends one back, so stored items never
 * keep it. Players with the mod get the same hint from their own tooltip instead.
 *
 * <p>The box or ender chest a player has open also shows an "Open now" line in its slot, by the same rules. Clients
 * with a version of the mod that greys out the open item instead (see {@link OpenedItemPayload}) don't get it.
 */
public final class OpenHints {
    private static final Component HINT = Component.literal("Right-click to open")
            .withStyle(style -> style.withColor(ChatFormatting.GRAY).withItalic(false));
    private static final Component OPEN_NOW = Component.literal("Open now")
            .withStyle(style -> style.withColor(ChatFormatting.YELLOW).withItalic(false));
    // Players whose open item showed the "Open now" line when its screen closed; see refreshClosed.
    private static final Map<UUID, PortableSession> CLOSED_WITH_LINE = new HashMap<>();

    private OpenHints() {
    }

    /** The copy of {@code stack} to show this player. Returns {@code stack} itself when nothing is added. */
    public static ItemStack forDisplay(ServerPlayer player, ItemStack stack) {
        if (stack.isEmpty() || !wantsHint(player) || !hintApplies(stack)) {
            return stack;
        }
        ItemStack shown = stack.copy();
        ItemLore lore = shown.getOrDefault(DataComponents.LORE, ItemLore.EMPTY);
        shown.set(DataComponents.LORE, lore.withLineAdded(HINT));
        return shown;
    }

    public static List<ItemStack> forDisplay(ServerPlayer player, List<ItemStack> stacks) {
        if (!wantsHint(player)) {
            return stacks;
        }
        List<ItemStack> shown = new ArrayList<>(stacks.size());
        for (ItemStack stack : stacks) {
            shown.add(forDisplay(player, stack));
        }
        return shown;
    }

    /** The copy of the item in menu slot {@code slotIndex} to show, with "Open now" added if it's the open item. */
    public static ItemStack forDisplay(ServerPlayer player, AbstractContainerMenu menu, int slotIndex, ItemStack shown) {
        if (shown.isEmpty() || !isOpenItemSlot(menu, slotIndex) || !wantsOpenNow(player)) {
            return shown;
        }
        ItemStack marked = shown.copy();
        ItemLore lore = marked.getOrDefault(DataComponents.LORE, ItemLore.EMPTY);
        marked.set(DataComponents.LORE, lore.withLineAdded(OPEN_NOW));
        return marked;
    }

    public static List<ItemStack> forDisplay(ServerPlayer player, AbstractContainerMenu menu, List<ItemStack> shown) {
        if (!(menu instanceof PortableMenus.PortableMenu) || !wantsOpenNow(player)) {
            return shown;
        }
        List<ItemStack> marked = new ArrayList<>(shown.size());
        for (int index = 0; index < shown.size(); index++) {
            marked.add(forDisplay(player, menu, index, shown.get(index)));
        }
        return marked;
    }

    /**
     * Whether menu slot {@code slotIndex} holds the item whose screen this is. A box opened from inside another box
     * isn't in any slot of its own screen, so only an item opened straight from a slot is marked.
     */
    public static boolean isOpenItemSlot(AbstractContainerMenu menu, int slotIndex) {
        return menu instanceof PortableMenus.PortableMenu portable && portable.session().nestedSteps().isEmpty()
                && slotIndex >= 0 && slotIndex < menu.slots.size() && menu.slots.get(slotIndex) instanceof LockedSlot;
    }

    /** The open item's screen closed; its slot is sent again next tick so the client drops the "Open now" line. */
    static void closed(PortableSession session) {
        if (session.nestedSteps().isEmpty() && wantsOpenNow(session.player())) {
            CLOSED_WITH_LINE.put(session.player().getUUID(), session);
        }
    }

    /**
     * Run at the end of each server tick. The client's own copy of the item still carries the line after the box
     * screen closes, and the inventory screen takes over the box screen's record of what the client has, so the
     * server wouldn't otherwise send the plain item again. Forgetting that record makes it resend the slot.
     */
    static void refreshClosed(MinecraftServer server) {
        if (CLOSED_WITH_LINE.isEmpty()) {
            return;
        }
        for (PortableSession session : CLOSED_WITH_LINE.values()) {
            ServerPlayer player = server.getPlayerList().getPlayer(session.player().getUUID());
            if (player == null) {
                continue;
            }
            AbstractContainerMenu inventoryMenu = player.inventoryMenu;
            for (int index = 0; index < inventoryMenu.slots.size(); index++) {
                Slot slot = inventoryMenu.slots.get(index);
                if (session.isLockedSlot(slot.container, slot.getContainerSlot())) {
                    inventoryMenu.setRemoteSlot(index, ItemStack.EMPTY);
                }
            }
        }
        CLOSED_WITH_LINE.clear();
    }

    /** Removes the lines this class adds when a client sends an item back, restoring it exactly as it was stored. */
    public static ItemStack strip(ItemStack stack) {
        ItemLore lore = stack.get(DataComponents.LORE);
        if (lore == null || !lore.lines().contains(HINT) && !lore.lines().contains(OPEN_NOW)) {
            return stack;
        }
        List<Component> lines = new ArrayList<>(lore.lines());
        lines.removeIf(line -> line.equals(HINT) || line.equals(OPEN_NOW));
        ItemStack restored = stack.copy();
        // Every item has empty lore by default, so setting it back to empty clears the item's own entry. Removing
        // the component instead would mark it as deliberately missing, and the item would no longer stack.
        restored.set(DataComponents.LORE, lines.isEmpty() ? ItemLore.EMPTY : new ItemLore(lines));
        return restored;
    }

    private static boolean wantsHint(ServerPlayer player) {
        // Clients with this mod show their own tooltip line instead.
        return ServerConfig.get().openHintLore && player.connection != null
                && !ServerPlayNetworking.canSend(player, ReturnToInventoryPayload.TYPE);
    }

    private static boolean wantsOpenNow(ServerPlayer player) {
        return ServerConfig.get().openNowLore && player.connection != null
                && !ServerPlayNetworking.canSend(player, OpenedItemPayload.TYPE);
    }

    private static boolean hintApplies(ItemStack stack) {
        PortableKind kind = PortableKind.of(stack);
        return kind != null && kind.enabled();
    }
}
