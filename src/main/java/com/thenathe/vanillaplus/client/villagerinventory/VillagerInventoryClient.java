package com.thenathe.vanillaplus.client.villagerinventory;

import com.thenathe.vanillaplus.villagerinventory.VillagerScreenPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;

/**
 * Swaps vanilla's one-row chest screen for {@link VillagerInventoryScreen} when the server has said that the screen
 * about to open shows a villager's inventory. The menu underneath stays vanilla's, so clicks work as for anyone else.
 */
public final class VillagerInventoryClient {
    private static final int NONE = -1;

    private static int pendingContainerId = NONE;
    private static int pendingEntityId;

    private VillagerInventoryClient() {
    }

    public static void initialize() {
        ClientPlayNetworking.registerGlobalReceiver(VillagerScreenPayload.TYPE, (payload, context) -> {
            pendingContainerId = payload.containerId();
            pendingEntityId = payload.entityId();
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> pendingContainerId = NONE);
    }

    /** Opens the villager screen for this menu if the server announced one; false leaves it to vanilla. */
    public static boolean openScreen(MenuType<?> type, Minecraft minecraft, int containerId, Component title) {
        if (pendingContainerId == NONE || type != MenuType.GENERIC_9x1) {
            return false;
        }
        boolean announced = pendingContainerId == containerId;
        pendingContainerId = NONE;
        if (!announced || minecraft.player == null || minecraft.level == null
                || !(minecraft.level.getEntity(pendingEntityId) instanceof AbstractVillager villager)) {
            return false;
        }
        ChestMenu menu = ChestMenu.oneRow(containerId, minecraft.player.getInventory());
        minecraft.player.containerMenu = menu;
        minecraft.gui.setScreen(new VillagerInventoryScreen(menu, minecraft.player.getInventory(), title, villager));
        return true;
    }
}
