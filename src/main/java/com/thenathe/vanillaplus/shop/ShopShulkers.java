package com.thenathe.vanillaplus.shop;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.ShulkerBoxBlock;

import java.util.List;

/** Shulker items inside ordinary chest inventories; placed shulkers are not shop containers. */
public final class ShopShulkers {
	private ShopShulkers() { }

	public static boolean isShulker(final Item item) {
		return item instanceof BlockItem blockItem && blockItem.getBlock() instanceof ShulkerBoxBlock;
	}

	/** A shulker offer describes its color/type, and transfers the actual box including all components. */
	public static boolean matches(final ItemStack stack, final Item item) {
		return !stack.isEmpty() && stack.getItem() == item
			&& (isShulker(item) || ItemStack.isSameItemSameComponents(stack, new ItemStack(item)));
	}

	static boolean mayUnpack(final ItemStack stack, final ShopItems.Offer goods, final ShopItems.Offer price) {
		return !stack.isEmpty() && stack.getCount() == 1 && isShulker(stack.getItem())
			&& stack.getItem() != goods.item() && stack.getItem() != price.item();
	}

	/** Avoid allocating copies of every occupied nested slot when its item is irrelevant. */
	static List<ItemStack> contentsIfPresent(final ItemStack box, final Item wanted) {
		ItemContainerContents contents = box.get(DataComponents.CONTAINER);
		if (contents == null) return null;
		for (var entry : contents.nonEmptyItems()) {
			if (entry.item().value() == wanted) return contents.itemCopies().toList();
		}
		return null;
	}

	static void saveContents(final ItemStack box, final List<ItemStack> contents) {
		box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(contents));
	}
}
