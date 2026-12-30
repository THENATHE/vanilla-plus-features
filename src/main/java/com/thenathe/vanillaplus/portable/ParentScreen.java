package com.thenathe.vanillaplus.portable;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import org.jspecify.annotations.Nullable;

/** The screen to go back to when the player closes an opened box or station: the chest, box or station it was opened from. */
public sealed interface ParentScreen {
    /** Reopens the screen if it is still allowed; does nothing otherwise. */
    void reopen(ServerPlayer player);

    /**
     * A container the server opened through a menu provider, such as a chest, barrel or ender chest block. For an
     * ender chest block the block itself is remembered, so the reopened screen keeps the usual distance check.
     */
    record Provider(MenuProvider provider, @Nullable EnderChestBlockEntity enderChestBlock) implements ParentScreen {
        @Override
        public void reopen(ServerPlayer player) {
            if (enderChestBlock != null) {
                if (enderChestBlock.isRemoved() || !enderChestBlock.stillValid(player)) {
                    // Walked away from the block: fall back to a carried ender chest, if there is one.
                    if (EnderChestAccess.carriesEnderChest(player) && PortableKind.ENDER_CHEST.enabled()) {
                        PortableOpening.openCarriedEnderChest(player);
                    }
                    return;
                }
                player.getEnderChestInventory().setActiveChest(enderChestBlock);
            }
            player.openMenu(provider);
        }
    }

    /** Another opened box, for example the shulker box an ender chest item was opened from. */
    record Portable(PortableSession session) implements ParentScreen {
        @Override
        public void reopen(ServerPlayer player) {
            PortableOpening.reopen(session);
        }
    }
}
