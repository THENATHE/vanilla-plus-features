package com.thenathe.vanillaplus.shop;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Stages the complete exchange before publishing either inventory's changes. */
public final class ShopInventory {
	private ShopInventory() { }

	public static String trade(final ServerPlayer player, final Container chest, final ShopItems.Offer goods,
			final ShopItems.Offer price, final boolean buying, final boolean serverShop) {
		String error = trade(player.getInventory(), Inventory.INVENTORY_SIZE, chest, goods, price, buying,
			serverShop, stack -> player.drop(stack, false, net.minecraft.util.Prediction.SERVER_ONLY));
		if (error == null) {
			player.inventoryMenu.broadcastChanges();
			player.containerMenu.broadcastChanges();
		}
		return error;
	}

	// Kept independent of player entities so actual Minecraft containers can exercise the transaction in tests.
	static String trade(final Container player, final int playerSlots, final Container chest,
			final ShopItems.Offer goods, final ShopItems.Offer price, final boolean buying,
			final boolean serverShop, final Consumer<ItemStack> overflow) {
		if (goods.item() == price.item()) return "The sale item and currency must be different items.";
		if (!serverShop && chest == null) return "This shop needs an attached chest.";
		if (chest == player) return "The shop chest is unavailable.";
		ShopItems.Offer payment = buying ? price : goods;
		ShopItems.Offer delivery = buying ? goods : price;
		ItemStack[] playerAfter = snapshot(player, Math.min(playerSlots, player.getContainerSize()));
		ItemStack[] chestAfter = chest == null ? null : snapshot(chest, chest.getContainerSize());
		List<ItemStack> paid = new ArrayList<>();
		if (remove(playerAfter, payment, paid) != 0) {
			return buying ? "You do not have enough currency." : "You do not have enough items to sell.";
		}
		List<ItemStack> delivered = new ArrayList<>();
		if (serverShop) {
			ItemStack template = new ItemStack(delivery.item());
			if (chestAfter != null && ShopShulkers.isShulker(delivery.item())) {
				for (ItemStack stack : chestAfter) {
					if (ShopShulkers.matches(stack, delivery.item())) { template = stack; break; }
				}
			}
			append(delivered, template, delivery.count());
		} else {
			int remaining = remove(chestAfter, delivery, delivered);
			// Only the shop's physical chest inventory supplies nested stock; never open a player's boxes.
			for (ItemStack box : chestAfter) {
				if (remaining == 0) break;
				if (!ShopShulkers.mayUnpack(box, goods, price)) continue;
				List<ItemStack> contents = ShopShulkers.contentsIfPresent(box, delivery.item());
				if (contents == null) continue;
				int before = remaining;
				remaining = remove(contents.toArray(ItemStack[]::new), new ShopItems.Offer(delivery.item(), remaining), delivered);
				if (remaining != before) ShopShulkers.saveContents(box, contents);
			}
			if (remaining != 0) return buying ? "There is no stock left for this trade." : "The shop does not have enough currency.";
		}
		if (chestAfter != null) {
			for (ItemStack stack : paid) {
				int excess = insert(chestAfter, chest, stack);
				if (excess != 0 && !serverShop) return "The shop chest does not have room for this trade.";
			}
		}
		List<ItemStack> drops = new ArrayList<>();
		for (ItemStack stack : delivered) {
			int excess = insert(playerAfter, player, stack);
			append(drops, stack, excess);
		}
		if (chestAfter != null) commit(chest, chestAfter);
		commit(player, playerAfter);
		drops.forEach(overflow);
		return null;
	}

	private static ItemStack[] snapshot(final Container inventory, final int slots) {
		ItemStack[] result = new ItemStack[slots];
		for (int slot = 0; slot < slots; slot++) result[slot] = inventory.getItem(slot).copy();
		return result;
	}

	/** Return any missing quantity, retaining the exact stacks taken for the other party. */
	private static int remove(final ItemStack[] inventory, final ShopItems.Offer offer, final List<ItemStack> taken) {
		int remaining = offer.count();
		for (ItemStack stack : inventory) {
			if (!ShopShulkers.matches(stack, offer.item())) continue;
			int count = Math.min(remaining, stack.getCount());
			append(taken, stack, count);
			stack.shrink(count);
			remaining -= count;
			if (remaining == 0) return 0;
		}
		return remaining;
	}

	/** Consolidate adjacent identical source stacks, keeping scans bounded even for many sparse boxes. */
	private static void append(final List<ItemStack> result, final ItemStack template, int count) {
		int limit = template.getMaxStackSize();
		if (!result.isEmpty()) {
			ItemStack last = result.getLast();
			if (ItemStack.isSameItemSameComponents(last, template)) {
				int added = Math.min(count, Math.max(0, limit - last.getCount()));
				last.grow(added);
				count -= added;
			}
		}
		while (count > 0) {
			int added = Math.min(count, limit);
			result.add(template.copyWithCount(added));
			count -= added;
		}
	}

	private static int insert(final ItemStack[] inventory, final Container container, final ItemStack template) {
		int remaining = template.getCount();
		int limit = Math.min(template.getMaxStackSize(), container.getMaxStackSize(template));
		// Fill existing stacks first, then empty slots; equipment slots are excluded by playerSlots.
		for (int pass = 0; pass < 2; pass++) {
			for (int slot = 0; slot < inventory.length; slot++) {
				ItemStack stack = inventory[slot];
				if (!container.canPlaceItem(slot, template)) continue;
				if (pass == 0 && (stack.isEmpty() || !ItemStack.isSameItemSameComponents(stack, template))) continue;
				if (pass == 1 && !stack.isEmpty()) continue;
				int added = Math.min(remaining, Math.max(0, limit - (stack.isEmpty() ? 0 : stack.getCount())));
				if (added == 0) continue;
				if (stack.isEmpty()) inventory[slot] = template.copyWithCount(added);
				else stack.grow(added);
				remaining -= added;
				if (remaining == 0) return 0;
			}
		}
		return remaining;
	}

	private static void commit(final Container target, final ItemStack[] contents) {
		for (int slot = 0; slot < contents.length; slot++) {
			if (!ItemStack.matches(target.getItem(slot), contents[slot])) target.setItem(slot, contents[slot]);
		}
		target.setChanged();
	}
}
