package com.thenathe.vanillaplus.portable;

import com.thenathe.vanillaplus.portable.PortableMenus.PortableMenu;
import java.util.Optional;
import java.util.function.BiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CartographyTableMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.inventory.LoomMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.level.Level;

/**
 * Vanilla's crafting station screens, opened from an item instead of a placed block. Each is vanilla's own menu with
 * the session's checks in place of the "is the block still there" one, so every recipe and mixin works as at a block.
 *
 * <p>These screens hold the player's ingredients. Vanilla gives them back when the menu closes, but only if the menu
 * has a place in the world, so they are always opened with {@link AtPlayer}.
 */
final class StationMenus {
    private StationMenus() {
    }

    /** The station's place in the world: wherever the player is, for its sounds and the grindstone's experience. */
    record AtPlayer(Player player) implements ContainerLevelAccess {
        @Override
        public <T> Optional<T> evaluate(BiFunction<Level, BlockPos, T> action) {
            return Optional.of(action.apply(player.level(), player.blockPosition()));
        }
    }

    /**
     * Runs before vanilla gives the ingredients back. After a death that would put them into an inventory that has
     * already dropped, so they drop with the rest of the player's items instead.
     */
    private static void dropIngredientsOnDeath(AbstractContainerMenu menu, Player player) {
        if (!(player instanceof ServerPlayer serverPlayer) || !PortableMenus.losesItems(serverPlayer)) {
            return;
        }
        PortableMenus.dropCarriedOnDeath(menu, player);
        for (Slot slot : menu.slots) {
            // Never the result slot: what it shows hasn't been made yet, and its ingredients drop too.
            if (slot.getSection() == Slot.Section.INPUT || slot.getSection() == Slot.Section.SECOND_INPUT) {
                PortableMenus.dropAtDeath(serverPlayer, slot.container.removeItemNoUpdate(slot.getContainerSlot()));
            }
        }
    }

    static final class Crafting extends CraftingMenu implements PortableMenu {
        private final PortableSession session;

        Crafting(int containerId, Inventory inventory, PortableSession session) {
            super(containerId, inventory, new AtPlayer(inventory.player));
            this.session = session;
            PortableMenus.lockSlots(this, session);
        }

        @Override
        public PortableSession session() {
            return session;
        }

        @Override
        public void clicked(int slotIndex, int button, ContainerInput input, Player player) {
            if (PortableMenus.allowClick(this, session, slotIndex, button, input, player)) {
                super.clicked(slotIndex, button, input, player);
            }
        }

        @Override
        public boolean stillValid(Player player) {
            return session.valid();
        }

        @Override
        public void removed(Player player) {
            dropIngredientsOnDeath(this, player);
            super.removed(player);
            PortableOpening.sessionClosed(session);
        }
    }

    static final class Stonecutting extends StonecutterMenu implements PortableMenu {
        private final PortableSession session;

        Stonecutting(int containerId, Inventory inventory, PortableSession session) {
            super(containerId, inventory, new AtPlayer(inventory.player));
            this.session = session;
            PortableMenus.lockSlots(this, session);
        }

        @Override
        public PortableSession session() {
            return session;
        }

        @Override
        public void clicked(int slotIndex, int button, ContainerInput input, Player player) {
            if (PortableMenus.allowClick(this, session, slotIndex, button, input, player)) {
                super.clicked(slotIndex, button, input, player);
            }
        }

        @Override
        public boolean stillValid(Player player) {
            return session.valid();
        }

        @Override
        public void removed(Player player) {
            dropIngredientsOnDeath(this, player);
            super.removed(player);
            PortableOpening.sessionClosed(session);
        }
    }

    static final class Smithing extends SmithingMenu implements PortableMenu {
        private final PortableSession session;

        Smithing(int containerId, Inventory inventory, PortableSession session) {
            super(containerId, inventory, new AtPlayer(inventory.player));
            this.session = session;
            PortableMenus.lockSlots(this, session);
        }

        @Override
        public PortableSession session() {
            return session;
        }

        @Override
        public void clicked(int slotIndex, int button, ContainerInput input, Player player) {
            if (PortableMenus.allowClick(this, session, slotIndex, button, input, player)) {
                super.clicked(slotIndex, button, input, player);
            }
        }

        @Override
        public boolean stillValid(Player player) {
            return session.valid();
        }

        @Override
        public void removed(Player player) {
            dropIngredientsOnDeath(this, player);
            super.removed(player);
            PortableOpening.sessionClosed(session);
        }
    }

    static final class Weaving extends LoomMenu implements PortableMenu {
        private final PortableSession session;

        Weaving(int containerId, Inventory inventory, PortableSession session) {
            super(containerId, inventory, new AtPlayer(inventory.player));
            this.session = session;
            PortableMenus.lockSlots(this, session);
        }

        @Override
        public PortableSession session() {
            return session;
        }

        @Override
        public void clicked(int slotIndex, int button, ContainerInput input, Player player) {
            if (PortableMenus.allowClick(this, session, slotIndex, button, input, player)) {
                super.clicked(slotIndex, button, input, player);
            }
        }

        @Override
        public boolean stillValid(Player player) {
            return session.valid();
        }

        @Override
        public void removed(Player player) {
            dropIngredientsOnDeath(this, player);
            super.removed(player);
            PortableOpening.sessionClosed(session);
        }
    }

    static final class Cartography extends CartographyTableMenu implements PortableMenu {
        private final PortableSession session;

        Cartography(int containerId, Inventory inventory, PortableSession session) {
            super(containerId, inventory, new AtPlayer(inventory.player));
            this.session = session;
            PortableMenus.lockSlots(this, session);
        }

        @Override
        public PortableSession session() {
            return session;
        }

        @Override
        public void clicked(int slotIndex, int button, ContainerInput input, Player player) {
            if (PortableMenus.allowClick(this, session, slotIndex, button, input, player)) {
                super.clicked(slotIndex, button, input, player);
            }
        }

        @Override
        public boolean stillValid(Player player) {
            return session.valid();
        }

        @Override
        public void removed(Player player) {
            dropIngredientsOnDeath(this, player);
            super.removed(player);
            PortableOpening.sessionClosed(session);
        }
    }

    static final class Grinding extends GrindstoneMenu implements PortableMenu {
        private final PortableSession session;

        Grinding(int containerId, Inventory inventory, PortableSession session) {
            super(containerId, inventory, new AtPlayer(inventory.player));
            this.session = session;
            PortableMenus.lockSlots(this, session);
        }

        @Override
        public PortableSession session() {
            return session;
        }

        @Override
        public void clicked(int slotIndex, int button, ContainerInput input, Player player) {
            if (PortableMenus.allowClick(this, session, slotIndex, button, input, player)) {
                super.clicked(slotIndex, button, input, player);
            }
        }

        @Override
        public boolean stillValid(Player player) {
            return session.valid();
        }

        @Override
        public void removed(Player player) {
            dropIngredientsOnDeath(this, player);
            super.removed(player);
            PortableOpening.sessionClosed(session);
        }
    }
}
