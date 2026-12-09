package com.thenathe.vanillaplus.shop;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;

import java.util.ArrayList;
import java.util.List;

/** Exercises real immutable container components and physical inventory commits. */
final class ShopShulkerTest {
	private static int checks;
	private ShopShulkerTest() { }

	static int run() {
		withdrawsAcrossPhysicalAndBoxStock();
		failedNestedTradesAreAtomic();
		kitTransfersPreserveContents();
		serverKitsCloneTemplates();
		keepsWholeKitsSeparateFromLooseStock();
		maximumClusterSparseBoxes();
		return checks;
	}

	private static void withdrawsAcrossPhysicalAndBoxStock() {
		ItemStack namedBox = box(blueShulker(), new ItemStack(Items.OAK_LOG, 64), new ItemStack(Items.DIAMOND, 5));
		namedBox.set(DataComponents.CUSTOM_NAME, Component.literal("Warehouse"));
		var chest = container(5, new ItemStack(Items.OAK_LOG, 10), namedBox,
			box(Items.SHULKER_BOX, new ItemStack(Items.OAK_LOG, 64)));
		var player = container(4, new ItemStack(Items.EMERALD, 2));
		List<ItemStack> drops = new ArrayList<>();
		require(trade(player, chest, Items.OAK_LOG, 100, Items.EMERALD, 2, true, false, drops) == null,
			"loose stock and multiple colored shulkers fund one purchase");
		require(count(player, Items.OAK_LOG) == 100 && count(chest, Items.EMERALD) == 2, "buyer receives stock and physical chest gets payment");
		require(nestedCount(chest.getItem(1), Items.OAK_LOG) == 0 && nestedCount(chest.getItem(2), Items.OAK_LOG) == 38,
			"only required nested stock is removed");
		require(nestedCount(chest.getItem(1), Items.DIAMOND) == 5, "unrelated nested items survive");
		require(chest.getItem(1).get(DataComponents.CUSTOM_NAME).getString().equals("Warehouse"), "box name survives withdrawal");
		require(count(chest, blueShulker()) == 1 && count(chest, Items.SHULKER_BOX) == 1 && drops.isEmpty(),
			"emptied source boxes remain in physical chest");

		chest = container(3, box(Items.SHULKER_BOX, new ItemStack(Items.EMERALD, 9)));
		player = container(2, new ItemStack(Items.OAK_LOG, 64));
		require(trade(player, chest, Items.OAK_LOG, 64, Items.EMERALD, 3, false, false, drops) == null,
			"reverse sale can draw currency from shulkers");
		require(nestedCount(chest.getItem(0), Items.EMERALD) == 6 && count(chest, Items.OAK_LOG) == 64,
			"sale preserves remaining boxed currency and deposits goods outside boxes");
	}

	private static void failedNestedTradesAreAtomic() {
		var player = container(3, new ItemStack(Items.EMERALD, 1));
		var chest = container(2, box(Items.SHULKER_BOX, new ItemStack(Items.OAK_LOG, 32)));
		assertFailure(player, chest, Items.OAK_LOG, 64, Items.EMERALD, 1, "stock");
		// Removing the last item inside a shulker does not free its physical chest slot.
		chest = container(1, box(Items.SHULKER_BOX, new ItemStack(Items.OAK_LOG, 64)));
		assertFailure(player, chest, Items.OAK_LOG, 64, Items.EMERALD, 1, "room");
		ItemStack named = new ItemStack(Items.OAK_LOG, 64);
		named.set(DataComponents.CUSTOM_NAME, Component.literal("Keep"));
		chest = container(2, box(Items.SHULKER_BOX, named));
		assertFailure(player, chest, Items.OAK_LOG, 1, Items.EMERALD, 1, "stock");
		player = container(2, box(Items.SHULKER_BOX, new ItemStack(Items.EMERALD, 64)));
		chest = container(2, new ItemStack(Items.OAK_LOG, 64));
		assertFailure(player, chest, Items.OAK_LOG, 64, Items.EMERALD, 1, "currency");
	}

	private static void kitTransfersPreserveContents() {
		ItemStack first = box(redShulker(), new ItemStack(Items.DIAMOND_SWORD), new ItemStack(Items.BREAD, 32));
		first.set(DataComponents.CUSTOM_NAME, Component.literal("Adventure kit"));
		ItemStack second = box(redShulker(), new ItemStack(Items.DIAMOND, 7));
		var chest = container(3, first, second);
		var player = container(2, new ItemStack(Items.EMERALD, 2), new ItemStack(Items.STONE, 64));
		List<ItemStack> drops = new ArrayList<>();
		require(trade(player, chest, redShulker(), 2, Items.EMERALD, 2, true, false, drops) == null,
			"two distinct kits can be purchased in one transaction");
		require(ItemStack.matches(player.getItem(0), first), "inventory receives exact first kit");
		require(drops.size() == 1 && ItemStack.matches(drops.getFirst(), second), "overflow drops exact second kit with contents");
		require(count(chest, redShulker()) == 0 && count(chest, Items.EMERALD) == 2, "kit boxes transfer once");
		require(trade(player, chest, redShulker(), 1, Items.EMERALD, 1, false, false, drops) == null,
			"player may sell a filled named kit back");
		require(ItemStack.matches(chest.getItem(1), first) && count(player, Items.EMERALD) == 1,
			"sold kit retains every component in chest");

		chest = container(2, new ItemStack(Items.OAK_LOG, 64));
		player = container(2, second);
		require(trade(player, chest, Items.OAK_LOG, 64, redShulker(), 1, true, false, drops) == null,
			"filled shulker may be the currency");
		require(ItemStack.matches(chest.getItem(0), second), "shulker currency keeps contents");
		require(ShopShulkers.matches(first, redShulker()) && !ShopShulkers.matches(first, blueShulker()),
			"held matching accepts kit data but requires exact box color");
		chest = container(1, first);
		player = container(2, new ItemStack(Items.EMERALD, 1));
		assertFailure(player, chest, redShulker(), 2, Items.EMERALD, 1, "stock");
	}

	private static void serverKitsCloneTemplates() {
		ItemStack kit = box(Items.SHULKER_BOX, new ItemStack(Items.DIAMOND, 64));
		kit.set(DataComponents.CUSTOM_NAME, Component.literal("Server kit"));
		var chest = container(3, kit);
		var player = container(3, new ItemStack(Items.EMERALD, 2));
		List<ItemStack> drops = new ArrayList<>();
		for (int n = 0; n < 2; n++) require(trade(player, chest, Items.SHULKER_BOX, 1, Items.EMERALD, 1, true, true, drops) == null,
			"server kit purchases repeat without consuming template");
		require(ItemStack.matches(chest.getItem(0), kit) && count(player, Items.SHULKER_BOX) == 2, "server template survives and both copies are delivered");
		for (int slot = 0; slot < player.getContainerSize(); slot++) {
			if (player.getItem(slot).getItem() == Items.SHULKER_BOX) require(ItemStack.matches(player.getItem(slot), kit), "server kit copy keeps components");
		}
		player = container(1, new ItemStack(Items.EMERALD, 1));
		require(trade(player, null, Items.SHULKER_BOX, 1, Items.EMERALD, 1, true, true, drops) == null,
			"chestless server shop supplies empty shulker");
		require(ItemStack.matches(player.getItem(0), new ItemStack(Items.SHULKER_BOX)), "absent template yields ordinary empty box");
	}

	private static void keepsWholeKitsSeparateFromLooseStock() {
		ItemStack kit = box(Items.SHULKER_BOX, new ItemStack(Items.EMERALD, 64));
		var chest = container(2, kit);
		var player = container(2, box(Items.SHULKER_BOX, new ItemStack(Items.DIAMOND, 5)));
		List<ItemStack> before = chest.getItems().stream().map(ItemStack::copy).toList();
		List<ItemStack> playerBefore = player.getItems().stream().map(ItemStack::copy).toList();
		List<ItemStack> drops = new ArrayList<>();
		String error = trade(player, chest, Items.SHULKER_BOX, 1, Items.EMERALD, 1, false, false, drops);
		require(error != null && error.contains("currency"), "a box offered as a kit cannot also fund its own currency");
		require(ItemStack.listMatches(before, chest.getItems()) && ItemStack.listMatches(playerBefore, player.getItems()),
			"excluded kit contents remain untouched on both sides");
	}

	private static void maximumClusterSparseBoxes() {
		var chest = new SimpleContainer(6912);
		ItemStack irrelevant = box(blueShulker(), new ItemStack(Items.STONE, 64));
		for (int slot = 0; slot < 6910; slot++) chest.setItem(slot, irrelevant.copy());
		chest.setItem(6910, box(Items.SHULKER_BOX, new ItemStack(Items.OAK_LOG, 64)));
		var player = container(2, new ItemStack(Items.EMERALD, 1));
		long start = System.nanoTime();
		require(trade(player, chest, Items.OAK_LOG, 64, Items.EMERALD, 1, true, false, new ArrayList<>()) == null,
			"maximum cluster finds stock after thousands of irrelevant boxes");
		require(nestedCount(chest.getItem(6910), Items.OAK_LOG) == 0 && count(chest, Items.EMERALD) == 1,
			"maximum cluster commits only needed boxed stock and physical payment");
		System.out.println("Maximum shulker-filled cluster trade (6,912 physical slots): " + ((System.nanoTime() - start) / 1_000_000) + " ms");
	}

	private static void assertFailure(final SimpleContainer player, final SimpleContainer chest, final Item goods,
			final int amount, final Item price, final int cost, final String message) {
		List<ItemStack> p = player.getItems().stream().map(ItemStack::copy).toList();
		List<ItemStack> c = chest.getItems().stream().map(ItemStack::copy).toList();
		List<ItemStack> drops = new ArrayList<>();
		String error = trade(player, chest, goods, amount, price, cost, true, false, drops);
		require(error != null && error.contains(message), "nested/kit failure reports " + message);
		require(ItemStack.listMatches(p, player.getItems()) && ItemStack.listMatches(c, chest.getItems()) && drops.isEmpty(),
			"nested/kit failure preserves both inventories and drops nothing");
	}
	private static String trade(final SimpleContainer player, final SimpleContainer chest, final Item goods, final int amount,
			final Item price, final int cost, final boolean buy, final boolean server, final List<ItemStack> drops) {
		return ShopInventory.trade(player, player.getContainerSize(), chest, new ShopItems.Offer(goods, amount),
			new ShopItems.Offer(price, cost), buy, server, drops::add);
	}
	private static Item blueShulker() { return ShopItems.parse("1 blue_shulker_box").item(); }
	private static Item redShulker() { return ShopItems.parse("1 red_shulker_box").item(); }
	private static ItemStack box(final Item item, final ItemStack... contents) {
		ItemStack box = new ItemStack(item);
		box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(contents)));
		return box;
	}
	private static int nestedCount(final ItemStack box, final Item item) {
		return box.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyItemCopyStream()
			.filter(stack -> stack.getItem() == item).mapToInt(ItemStack::getCount).sum();
	}
	private static int count(final SimpleContainer container, final Item item) {
		return container.getItems().stream().filter(stack -> stack.getItem() == item).mapToInt(ItemStack::getCount).sum();
	}
	private static SimpleContainer container(final int size, final ItemStack... contents) {
		SimpleContainer result = new SimpleContainer(size);
		for (int slot = 0; slot < contents.length; slot++) result.setItem(slot, contents[slot].copy());
		return result;
	}
	private static void require(final boolean value, final String message) {
		checks++;
		if (!value) throw new AssertionError(message);
	}
}
