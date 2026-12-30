package com.thenathe.vanillaplus.rulebook;

import com.thenathe.vanillaplus.network.ServerNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;

/**
 * The storage with the welcome items: vanilla's three-row chest screen over the saved list itself. Admins put their
 * own items in and can take them out again; players who accept get copies.
 */
final class WelcomeItemsMenu extends ChestMenu {
    private static final int ROWS = RuleBookData.WELCOME_SLOTS / 9;

    private WelcomeItemsMenu(int containerId, Inventory inventory, RuleBookData data) {
        super(MenuType.GENERIC_9x3, containerId, inventory, data.welcomeItems(), ROWS);
    }

    static void open(ServerPlayer admin) {
        // The provider can be asked again later, to come back after a box opened from this screen closes.
        admin.openMenu(new SimpleMenuProvider((containerId, inventory, viewer) ->
                viewer instanceof ServerPlayer player && ServerNetworking.mayEditSettings(player)
                        ? new WelcomeItemsMenu(containerId, inventory, RuleBookData.get(player.level().getServer()))
                        : null, RuleBook.message("items.title", "Welcome items")));
    }

    @Override
    public boolean stillValid(Player player) {
        return player instanceof ServerPlayer admin && ServerNetworking.mayEditSettings(admin);
    }
}
