package com.thenathe.vanillaplus.portable;

import com.thenathe.vanillaplus.features.AnvilLimit;
import java.util.List;
import net.minecraft.network.HashedStack;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerSynchronizer;
import net.minecraft.world.inventory.RemoteSlot;
import net.minecraft.world.item.ItemStack;

/**
 * Wraps the player's screen synchronizer so items sent to a player without the mod carry the open hint, and the
 * open item carries its "Open now" line. An anvil's result also carries its price where the screen wouldn't show it.
 *
 * <p>The client then reports the hinted copies back in its click packets. Each remote slot therefore accepts
 * either the real stack or its hinted copy as "already in sync", so the server doesn't resend every slot the
 * client touches.
 */
public final class HintingSynchronizer implements ContainerSynchronizer {
    private final ServerPlayer player;
    private final ContainerSynchronizer original;
    /** The price in the description of the anvil's result as last sent, or 0. */
    private int shownPrice;

    public HintingSynchronizer(ServerPlayer player, ContainerSynchronizer original) {
        this.player = player;
        this.original = original;
    }

    @Override
    public void sendInitialData(AbstractContainerMenu container, List<ItemStack> slotItems, ItemStack carried, int[] dataSlots) {
        List<ItemStack> shown = OpenHints.forDisplay(player, container, OpenHints.forDisplay(player, slotItems));
        shownPrice = AnvilLimit.unseenPrice(player, container);
        original.sendInitialData(container, AnvilLimit.forDisplay(player, container, shown), OpenHints.forDisplay(player, carried), dataSlots);
    }

    @Override
    public void sendSlotChange(AbstractContainerMenu container, int slotIndex, ItemStack itemStack) {
        ItemStack shown = OpenHints.forDisplay(player, container, slotIndex, OpenHints.forDisplay(player, itemStack));
        if (container instanceof AnvilMenu && slotIndex == AnvilMenu.RESULT_SLOT) {
            shownPrice = AnvilLimit.unseenPrice(player, container);
        }
        original.sendSlotChange(container, slotIndex, AnvilLimit.forDisplay(player, container, slotIndex, shown));
    }

    @Override
    public void sendCarriedChange(AbstractContainerMenu container, ItemStack itemStack) {
        original.sendCarriedChange(container, OpenHints.forDisplay(player, itemStack));
    }

    @Override
    public void sendDataChange(AbstractContainerMenu container, int id, int value) {
        original.sendDataChange(container, id, value);
        // Another item in the anvil can change the price alone, and then the game doesn't send the same result again.
        if (container instanceof AnvilMenu && AnvilLimit.unseenPrice(player, container) != shownPrice) {
            sendSlotChange(container, AnvilMenu.RESULT_SLOT, container.getSlot(AnvilMenu.RESULT_SLOT).getItem().copy());
        }
    }

    @Override
    public RemoteSlot createSlot() {
        return new HintAwareSlot(original.createSlot(), original.createSlot());
    }

    private final class HintAwareSlot implements RemoteSlot {
        private final RemoteSlot plain;
        private final RemoteSlot hinted;

        private HintAwareSlot(RemoteSlot plain, RemoteSlot hinted) {
            this.plain = plain;
            this.hinted = hinted;
        }

        @Override
        public void force(ItemStack outgoing) {
            plain.force(outgoing);
            hinted.force(outgoing);
        }

        @Override
        public void receive(HashedStack incoming) {
            plain.receive(incoming);
            hinted.receive(incoming);
        }

        @Override
        public boolean matches(ItemStack local) {
            if (plain.matches(local)) {
                return true;
            }
            ItemStack shown = OpenHints.forDisplay(player, local);
            return shown != local && hinted.matches(shown);
        }
    }
}
