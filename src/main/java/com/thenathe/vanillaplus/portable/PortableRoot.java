package com.thenathe.vanillaplus.portable;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/** The real slot an opened item, or the outermost item holding it, sits in. */
public sealed interface PortableRoot {
    ItemStack stack(ServerPlayer player);

    /** Tells the owning container that the stack in this slot was edited in place. */
    void markChanged(ServerPlayer player);

    /** Whether this exact slot is reachable for the player at all, regardless of what it holds. */
    boolean reachable(ServerPlayer player);

    /** Whether {@code container} slot {@code slot} is this root. */
    boolean isSlot(ServerPlayer player, Container container, int slot);

    /** A slot of the player's own inventory: 0 to 35 for the main inventory, 40 for the offhand. */
    record InventorySlot(int index) implements PortableRoot {
        @Override
        public ItemStack stack(ServerPlayer player) {
            return player.getInventory().getItem(index);
        }

        @Override
        public void markChanged(ServerPlayer player) {
            player.getInventory().setChanged();
        }

        @Override
        public boolean reachable(ServerPlayer player) {
            return true;
        }

        @Override
        public boolean isSlot(ServerPlayer player, Container container, int slot) {
            return container == player.getInventory() && slot == index;
        }
    }

    /** A slot of the player's ender chest contents. */
    record EnderSlot(int index) implements PortableRoot {
        @Override
        public ItemStack stack(ServerPlayer player) {
            return player.getEnderChestInventory().getItem(index);
        }

        @Override
        public void markChanged(ServerPlayer player) {
            player.getEnderChestInventory().setChanged();
        }

        @Override
        public boolean reachable(ServerPlayer player) {
            return true;
        }

        @Override
        public boolean isSlot(ServerPlayer player, Container container, int slot) {
            return container == player.getEnderChestInventory() && slot == index;
        }
    }

    /** A slot of another container the player had open, such as a chest or barrel. */
    record ContainerSlot(Container container, int index) implements PortableRoot {
        @Override
        public ItemStack stack(ServerPlayer player) {
            return index < container.getContainerSize() ? container.getItem(index) : ItemStack.EMPTY;
        }

        @Override
        public void markChanged(ServerPlayer player) {
            container.setChanged();
        }

        @Override
        public boolean reachable(ServerPlayer player) {
            if (container instanceof BlockEntity blockEntity && blockEntity.isRemoved()) {
                return false;
            }
            // For block containers this is the usual distance and "still there" check.
            return container.stillValid(player);
        }

        @Override
        public boolean isSlot(ServerPlayer player, Container other, int slot) {
            return other == container && slot == index;
        }
    }
}
