package com.thenathe.vanillaplus.villagerinventory;

import com.thenathe.vanillaplus.config.ServerConfig;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Vanilla's one-row chest menu over a villager's own inventory. The first eight slots are the villager's real
 * slots, so every viewer and the villager itself work on the same items and nothing is ever copied; the ninth shows
 * whether it has enough food to breed and can't be touched.
 */
public final class VillagerInventoryMenu extends ChestMenu {
    private final AbstractVillager villager;

    VillagerInventoryMenu(int containerId, Inventory inventory, AbstractVillager villager) {
        super(MenuType.GENERIC_9x1, containerId, inventory, new VillagerInventoryContainer(villager), 1);
        this.villager = villager;
        for (int index = 0; index < VillagerInventoryContainer.SIZE; index++) {
            Slot original = slots.get(index);
            Slot replacement = index == VillagerInventoryContainer.INFO_SLOT ? new InfoSlot(original) : new VillagerSlot(original, villager);
            replacement.index = original.index;
            slots.set(index, replacement);
        }
    }

    public AbstractVillager villager() {
        return villager;
    }

    @Override
    public void clicked(int slotIndex, int button, ContainerInput input, Player player) {
        // A villager that died, converted or unloaded since the last tick takes no more clicks; the screen closes
        // on the next validity check, and the client's guess is put right by the usual slot updates.
        if (player instanceof ServerPlayer serverPlayer && !VillagerInventories.stillValid(serverPlayer, villager)) {
            return;
        }
        super.clicked(slotIndex, button, input, player);
    }

    @Override
    protected boolean moveItemStackTo(ItemStack stack, int startSlot, int endSlot, boolean backwards) {
        if (startSlot < VillagerInventoryContainer.SIZE) {
            // Shift-clicking tops up matching stacks without asking the slot, so the put-in rule is checked here,
            // and the info slot is left out of the range.
            if (!ServerConfig.get().villagerInventoryEditable || !accepts(villager, stack)) {
                return false;
            }
            endSlot = Math.min(endSlot, VillagerInventoryContainer.INFO_SLOT);
        }
        return super.moveItemStackTo(stack, startSlot, endSlot, backwards);
    }

    /** Whether a player may put {@code stack} into the villager: only what it would pick up by itself. */
    static boolean accepts(AbstractVillager villager, ItemStack stack) {
        return villager.canPickUpLoot() && villager.level() instanceof ServerLevel level && villager.wantsToPickUp(level, stack);
    }

    private static final class VillagerSlot extends Slot {
        private final AbstractVillager villager;

        private VillagerSlot(Slot original, AbstractVillager villager) {
            super(original.container, original.getContainerSlot(), original.x, original.y, original.getSection());
            this.villager = villager;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return ServerConfig.get().villagerInventoryEditable && accepts(villager, stack);
        }

        @Override
        public boolean mayPickup(Player player) {
            return ServerConfig.get().villagerInventoryEditable;
        }
    }

    /** The breeding-food readout. Nothing can be taken from it, put on it or stacked onto it. */
    private static final class InfoSlot extends Slot {
        private InfoSlot(Slot original) {
            super(original.container, original.getContainerSlot(), original.x, original.y, original.getSection());
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public boolean mayPickup(Player player) {
            return false;
        }

        @Override
        public boolean allowModification(Player player) {
            return false;
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public int getMaxStackSize(ItemStack stack) {
            return 1;
        }
    }
}
