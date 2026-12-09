package com.thenathe.vanillaplus.shop;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** Transfers the entire selected stack, with its components, only when every item fits. */
public final class ShopDonations {
	private ShopDonations() { }

	public static String donate(final ServerPlayer player, final Container chest) {
		Inventory inventory = player.getInventory();
		int selected = inventory.getSelectedSlot();
		if (!Inventory.isHotbarSlot(selected)) return "Select a stack in your main hand to donate.";
		String error = donate(inventory, selected, chest);
		if (error == null) {
			player.inventoryMenu.broadcastChanges();
			player.containerMenu.broadcastChanges();
		}
		return error;
	}

	static String donate(final Container donor, final int selected, final Container chest) {
		if (chest == null || donor == chest) return "The donation chest is unavailable.";
		if (selected < 0 || selected >= donor.getContainerSize()) return "Select a stack in your main hand to donate.";
		ItemStack gift = donor.getItem(selected).copy();
		if (gift.isEmpty()) return "Hold the stack you want to donate in your main hand.";
		ItemStack[] after = new ItemStack[chest.getContainerSize()];
		for (int slot = 0; slot < after.length; slot++) after[slot] = chest.getItem(slot).copy();
		int remaining = gift.getCount();
		int limit = Math.min(gift.getMaxStackSize(), chest.getMaxStackSize(gift));
		for (int pass = 0; pass < 2 && remaining > 0; pass++) {
			for (int slot = 0; slot < after.length && remaining > 0; slot++) {
				ItemStack existing = after[slot];
				if (!chest.canPlaceItem(slot, gift)) continue;
				if (pass == 0 && (existing.isEmpty() || !ItemStack.isSameItemSameComponents(existing, gift))) continue;
				if (pass == 1 && !existing.isEmpty()) continue;
				int count = Math.min(remaining, Math.max(0, limit - (existing.isEmpty() ? 0 : existing.getCount())));
				if (count == 0) continue;
				if (existing.isEmpty()) after[slot] = gift.copyWithCount(count);
				else existing.grow(count);
				remaining -= count;
			}
		}
		if (remaining != 0) return "The donation chest does not have room for your whole held stack.";
		for (int slot = 0; slot < after.length; slot++) chest.setItem(slot, after[slot]);
		donor.setItem(selected, ItemStack.EMPTY);
		chest.setChanged();
		donor.setChanged();
		return null;
	}
}
