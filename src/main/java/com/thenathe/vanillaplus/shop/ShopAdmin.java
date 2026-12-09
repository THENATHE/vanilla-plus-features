package com.thenathe.vanillaplus.shop;

import com.thenathe.vanillaplus.protection.claim.Permissions;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ChestMenu;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Explicit, per-session administration; owning or trading with a shop never enables this. */
public final class ShopAdmin {
    private static final Set<UUID> ACTIVE = new HashSet<>();
    private ShopAdmin() { }

    public static void register() {
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> ACTIVE.remove(handler.player.getUUID()));
    }

    public static boolean active(ServerPlayer player) {
        if (!ACTIVE.contains(player.getUUID())) return false;
        if (Permissions.admin(player)) return true;
        ACTIVE.remove(player.getUUID());
        return false;
    }

    public static int toggle(ServerPlayer player) {
        if (!Permissions.admin(player)) {
            ACTIVE.remove(player.getUUID());
            closeUnauthorizedMenu(player);
            player.sendSystemMessage(ShopMessages.error("Only an operator or protection administrator can use /shop admin."));
            return 0;
        }
        if (ACTIVE.remove(player.getUUID())) {
            closeUnauthorizedMenu(player);
            player.sendSystemMessage(ShopMessages.info("Shop admin disabled. Normal chest and sign permissions apply."));
        } else {
            ACTIVE.add(player.getUUID());
            player.sendSystemMessage(ShopMessages.success("Shop admin enabled. You can open and break all shop, donation and locked chests. Sneak-click their signs to edit or remove them. Run /shop admin again to disable."));
        }
        return 1;
    }

    private static void closeUnauthorizedMenu(ServerPlayer player) {
        if (player.containerMenu instanceof ChestMenu menu && !ShopService.canUseContainer(player, menu.getContainer()))
            player.closeContainer();
    }

    public static void clear() { ACTIVE.clear(); }
}
