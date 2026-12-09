package com.thenathe.vanillaplus.portable;

import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRules;

/**
 * The two screens an opened item shows: vanilla's shulker box and 3-row chest menus, so players without the mod
 * see the screens they already know. Both lock the slots around the opened item and check it before every click.
 */
public final class PortableMenus {
    private PortableMenus() {
    }

    /** Implemented by both menus so the rest of the mod can find the session behind an open screen. */
    public interface PortableMenu {
        PortableSession session();
    }

    /** Replaces every slot that holds the opened item, or an item around it, with a locked copy. */
    static void lockSlots(AbstractContainerMenu menu, PortableSession session) {
        NonNullList<Slot> slots = menu.slots;
        for (int index = 0; index < slots.size(); index++) {
            Slot slot = slots.get(index);
            if (session.isLockedSlot(slot.container, slot.getContainerSlot())) {
                slots.set(index, new LockedSlot(slot));
            }
        }
    }

    /**
     * Whether a click may go ahead. A click on a locked slot, a number-key or offhand swap involving the locked
     * inventory slot, or any click after the opened item moved is dropped; in the last case the screen closes.
     */
    static boolean allowClick(AbstractContainerMenu menu, PortableSession session, int slotIndex, int button,
                              ContainerInput input, Player player) {
        if (!session.valid()) {
            PortableOpening.closeBecauseInvalid(session);
            return false;
        }
        if (slotIndex >= 0 && slotIndex < menu.slots.size() && menu.slots.get(slotIndex) instanceof LockedSlot) {
            return false;
        }
        if (input == ContainerInput.SWAP && session.isLockedSlot(player.getInventory(), button)) {
            return false;
        }
        return true;
    }

    /**
     * The screen of a player who just died closes after their items have already dropped. Vanilla would put an item
     * left on the cursor back into that emptied inventory, where it is lost on respawn, so it drops with the rest of
     * their items instead. With keepInventory the inventory is kept, and vanilla's handling is right.
     */
    static void dropCarriedOnDeath(AbstractContainerMenu menu, Player player) {
        ItemStack carried = menu.getCarried();
        if (carried.isEmpty() || player.isAlive() || !(player instanceof ServerPlayer serverPlayer)
                || serverPlayer.level().getGameRules().get(GameRules.KEEP_INVENTORY)) {
            return;
        }
        ItemEntity dropped = serverPlayer.createItemStackToDrop(carried, true, false);
        if (dropped != null) {
            serverPlayer.level().addFreshEntity(dropped);
        }
        menu.setCarried(ItemStack.EMPTY);
    }

    /** Shulker box contents backed by the item: every change is written into the real item straight away. */
    public static final class ItemContainer extends SimpleContainer {
        private PortableSession session;

        public ItemContainer(List<ItemStack> contents) {
            super(contents.size());
            for (int index = 0; index < contents.size(); index++) {
                setItem(index, contents.get(index));
            }
        }

        void attach(PortableSession session) {
            this.session = session;
        }

        PortableSession session() {
            return session;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            if (session != null && !session.ended() && !session.commitContents(getItems())) {
                PortableOpening.closeBecauseInvalid(session);
            }
        }

        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            // Never a box inside a box, however the item gets here.
            return stack.getItem().canFitInsideContainerItems();
        }
    }

    public static final class ShulkerMenu extends ShulkerBoxMenu implements PortableMenu {
        private final PortableSession session;

        ShulkerMenu(int containerId, Inventory inventory, ItemContainer container, PortableSession session) {
            super(containerId, inventory, container);
            this.session = session;
            lockSlots(this, session);
        }

        @Override
        public PortableSession session() {
            return session;
        }

        @Override
        public void clicked(int slotIndex, int button, ContainerInput input, Player player) {
            if (allowClick(this, session, slotIndex, button, input, player)) {
                super.clicked(slotIndex, button, input, player);
            }
        }

        @Override
        public boolean stillValid(Player player) {
            return !session.ended() && session.valid();
        }

        @Override
        public void removed(Player player) {
            dropCarriedOnDeath(this, player);
            super.removed(player);
            PortableOpening.sessionClosed(session);
        }
    }

    public static final class EnderChestMenu extends ChestMenu implements PortableMenu {
        private final PortableSession session;

        EnderChestMenu(int containerId, Inventory inventory, PortableSession session) {
            super(MenuType.GENERIC_9x3, containerId, inventory, session.player().getEnderChestInventory(), 3);
            this.session = session;
            lockSlots(this, session);
        }

        @Override
        public PortableSession session() {
            return session;
        }

        @Override
        public void clicked(int slotIndex, int button, ContainerInput input, Player player) {
            if (allowClick(this, session, slotIndex, button, input, player)) {
                super.clicked(slotIndex, button, input, player);
            }
        }

        @Override
        public boolean stillValid(Player player) {
            return !session.ended() && session.valid();
        }

        @Override
        public void removed(Player player) {
            dropCarriedOnDeath(this, player);
            super.removed(player);
            PortableOpening.sessionClosed(session);
        }
    }
}
