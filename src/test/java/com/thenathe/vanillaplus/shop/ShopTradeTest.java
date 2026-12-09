package com.thenathe.vanillaplus.shop;

import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.io.StringReader;

/** Runs against actual vanilla items and containers, without requiring a live server. */
public final class ShopTradeTest {
	private static int checks;
	private ShopTradeTest() { }

	public static void main(final String[] args) {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(VanillaRegistries.createWorldLookup()).forEach(pending -> pending.apply());
		parsesExactAndTruncatedNames();
		rejectsInvalidOffers();
		buysAndSellsMultipleStacks();
		failedTradesAreAtomic();
		capacityUsesFreedSlots();
		fillsInventoryBeforeDropping();
		serverTradesAreUnlimited();
		protectsSpecialItemComponents();
		respectsSmallStackLimits();
		excludesEquipmentSlots();
		resolvesKnownPlayerNames();
		choosesTradeDirection();
		signModeOverrides();
		checks += ShopShulkerTest.run();
		System.out.println("Shop trade regression checks passed: " + checks);
	}

	private static void signModeOverrides() {
		for (ShopSignMode mode : ShopSignMode.values()) {
			require(ShopSignMode.parse("  " + mode.title().toLowerCase(java.util.Locale.ROOT) + " ") == mode, "case-insensitive sign title " + mode);
			for (boolean configured : new boolean[]{false, true}) {
				require(mode.byHeldItem(configured) == (mode == ShopSignMode.HELD || mode == ShopSignMode.BARTER || (mode != ShopSignMode.CLICK && mode != ShopSignMode.STORE && configured)), "title interaction override " + mode);
				require(mode.buyOnly(configured) == (mode != ShopSignMode.STORE && mode != ShopSignMode.BARTER && (mode == ShopSignMode.ONE_WAY || mode == ShopSignMode.VENDOR || configured)), "title one-way override " + mode);
			}
		}
		require(ShopSignMode.parse("[Shop - Invalid]") == null && ShopSignMode.parse("[Locked]") == null, "unrecognized titles are not shops");
		var gson = new com.google.gson.Gson();
		ShopRecord legacy = gson.fromJson("{\"goods\":\"minecraft:oak_fence\"}", ShopRecord.class);
		require(legacy.mode() == ShopSignMode.DEFAULT, "old saved shops inherit server defaults");
		for (ShopSignMode mode : ShopSignMode.values()) {
			legacy.mode = mode;
			require(gson.fromJson(gson.toJson(legacy), ShopRecord.class).mode() == mode, "sign mode survives persistence " + mode);
		}
	}

	private static void choosesTradeDirection() {
		var goods = offer(Items.OAK_FENCE, 128);
		var price = offer(Items.EMERALD, 2);
		var defaults = new com.thenathe.vanillaplus.protection.config.ModConfig();
		require(!defaults.shopTradeByHeldItem && !defaults.shopBuyOnly, "new settings preserve legacy click trading");
		for (boolean right : new boolean[]{false, true}) {
			require(ShopInteraction.buying(ItemStack.EMPTY, goods, price, right, false, false) == right,
				"legacy direction follows mouse button");
			require(ShopInteraction.buying(new ItemStack(Items.EMERALD), goods, price, right, true, false),
				"currency in hand buys on either button regardless of held quantity");
			require(!ShopInteraction.buying(new ItemStack(Items.OAK_FENCE), goods, price, right, true, false),
				"goods in hand sells on either button");
			require(ShopInteraction.buying(new ItemStack(Items.EMERALD), goods, price, right, true, true),
				"buy-only accepts held currency on either button");
			for (ItemStack invalid : List.of(ItemStack.EMPTY, new ItemStack(Items.DIRT))) {
				boolean rejected = false;
				try { ShopInteraction.buying(invalid, goods, price, right, true, false); }
				catch (IllegalArgumentException expected) { rejected = true; }
				require(rejected, "held mode rejects unrelated or empty hand");
			}
			boolean rejected = false;
			try { ShopInteraction.buying(new ItemStack(Items.OAK_FENCE), goods, price, right, true, true); }
			catch (IllegalArgumentException expected) { rejected = true; }
			require(rejected, "buy-only rejects held goods before a transaction");
		}
		ItemStack named = new ItemStack(Items.EMERALD);
		named.set(DataComponents.CUSTOM_NAME, Component.literal("Special currency"));
		boolean rejected = false;
		try { ShopInteraction.buying(named, goods, price, true, true, false); }
		catch (IllegalArgumentException expected) { rejected = true; }
		require(rejected, "named item cannot select a plain-item exchange");
		rejected = false;
		try { ShopInteraction.buying(ItemStack.EMPTY, goods, price, false, false, true); }
		catch (IllegalArgumentException expected) { rejected = true; }
		require(rejected, "buy-only blocks legacy left-click selling");
		require(ShopInteraction.buying(ItemStack.EMPTY, goods, price, true, false, true), "buy-only keeps legacy right-click buying");
	}

	private static void parsesExactAndTruncatedNames() {
		require(ShopItems.parse("128 oak_fence").equals(offer(Items.OAK_FENCE, 128)), "exact ID and multi-stack quantity");
		require(ShopItems.parse(" 64 OAK FENCE ").item() == Items.OAK_FENCE, "spaces and case normalize");
		require(ShopItems.parse("1 minecraft:emerald").item() == Items.EMERALD, "explicit vanilla namespace");
		require(ShopItems.parse("64 oak_fen").item() == Items.OAK_FENCE, "shortest prefix completion wins");
		require(ShopItems.parse("64 waxed_weathered_cut_copper_sta").id().equals("minecraft:waxed_weathered_cut_copper_stairs"),
			"long item names accept a sign-sized prefix");
	}

	private static void rejectsInvalidOffers() {
		for (String line : List.of("0 emerald", "-1 emerald", "65537 emerald", "999999999999999 emerald", "1 air",
			"1 custom:emerald", "64", "emerald 1", "1 definitely_missing_item", "1 stone_", "1025 diamond_sword")) {
			boolean rejected = false;
			try { ShopItems.parse(line); } catch (IllegalArgumentException expected) { rejected = true; }
			require(rejected, "invalid or ambiguous offer rejected: " + line);
		}
	}

	private static void buysAndSellsMultipleStacks() {
		SimpleContainer player = container(5, new ItemStack(Items.EMERALD, 2));
		SimpleContainer chest = container(5, new ItemStack(Items.OAK_FENCE, 64), new ItemStack(Items.OAK_FENCE, 64));
		List<ItemStack> drops = new ArrayList<>();
		require(exchange(player, chest, 128, 2, true, false, drops) == null, "multi-stack purchase succeeds");
		require(count(player, Items.OAK_FENCE) == 128 && count(chest, Items.EMERALD) == 2, "buy transfers both sides");
		require(count(chest, Items.OAK_FENCE) == 0 && count(player, Items.EMERALD) == 0, "buy removes both payments");
		require(exchange(player, chest, 128, 2, false, false, drops) == null, "reverse sale succeeds");
		require(count(player, Items.EMERALD) == 2 && count(chest, Items.OAK_FENCE) == 128, "reverse restores both balances");
		require(drops.isEmpty(), "roomy inventories do not drop anything");
	}

	private static void failedTradesAreAtomic() {
		SimpleContainer player = container(3, new ItemStack(Items.EMERALD, 1));
		SimpleContainer chest = container(3, new ItemStack(Items.OAK_FENCE, 64));
		assertFailureUnchanged(player, chest, 64, 2, true, "currency");
		assertFailureUnchanged(player, chest, 128, 1, true, "stock");
		player = container(3, new ItemStack(Items.OAK_FENCE, 64));
		assertFailureUnchanged(player, chest, 64, 1, false, "currency");
		player = container(3, new ItemStack(Items.EMERALD, 1));
		chest = container(1, new ItemStack(Items.OAK_FENCE, 64));
		assertFailureUnchanged(player, chest, 32, 1, true, "room");
		String error = ShopInventory.trade(player, 3, chest, offer(Items.EMERALD, 1), offer(Items.EMERALD, 2), true, false, stack -> {
			throw new AssertionError("invalid trade cannot drop items");
		});
		require(error != null, "same-item exchange rejected");
	}

	private static void capacityUsesFreedSlots() {
		SimpleContainer player = container(1, new ItemStack(Items.EMERALD, 1));
		SimpleContainer chest = container(1, new ItemStack(Items.OAK_FENCE, 64));
		List<ItemStack> drops = new ArrayList<>();
		require(exchange(player, chest, 64, 1, true, false, drops) == null, "full inventories exchange into freed slots");
		require(count(player, Items.OAK_FENCE) == 64 && count(chest, Items.EMERALD) == 1 && drops.isEmpty(), "freed slots reused");
	}

	private static void fillsInventoryBeforeDropping() {
		SimpleContainer player = container(2, new ItemStack(Items.EMERALD, 2), new ItemStack(Items.OAK_FENCE, 60));
		SimpleContainer chest = container(4, new ItemStack(Items.OAK_FENCE, 64), new ItemStack(Items.OAK_FENCE, 64));
		List<ItemStack> drops = new ArrayList<>();
		require(exchange(player, chest, 128, 1, true, false, drops) == null, "overflow purchase succeeds");
		require(count(player, Items.OAK_FENCE) == 64, "partial stack filled first");
		require(drops.size() == 2 && drops.get(0).getCount() == 64 && drops.get(1).getCount() == 60,
			"remaining 124 items are dropped as legal stacks");
		require(count(chest, Items.EMERALD) == 1, "overflow still charges exactly once");
	}

	private static void serverTradesAreUnlimited() {
		SimpleContainer player = container(5, new ItemStack(Items.EMERALD, 2));
		List<ItemStack> drops = new ArrayList<>();
		require(exchange(player, null, 128, 1, true, true, drops) == null, "chestless server shop creates stock");
		require(exchange(player, null, 128, 1, false, true, drops) == null, "chestless server shop buys stock");
		require(count(player, Items.EMERALD) == 2 && count(player, Items.OAK_FENCE) == 0, "chestless trades consume incoming goods");
		SimpleContainer chest = container(1, new ItemStack(Items.STONE, 64));
		require(exchange(player, chest, 64, 1, true, true, drops) == null, "full server chest does not stop buying");
		require(exchange(player, chest, 64, 1, false, true, drops) == null, "full server chest does not stop selling");
		require(count(chest, Items.STONE) == 64 && count(player, Items.EMERALD) == 2, "server overflow voided without changing stored items");
		chest = container(1, new ItemStack(Items.EMERALD, 63));
		require(exchange(player, chest, 64, 2, true, true, drops) == null, "partly full server chest accepts payment");
		require(count(chest, Items.EMERALD) == 64 && count(player, Items.EMERALD) == 0, "stores what fits and voids only excess");
	}

	private static void protectsSpecialItemComponents() {
		ItemStack named = new ItemStack(Items.EMERALD, 64);
		named.set(DataComponents.CUSTOM_NAME, Component.literal("Keepsake"));
		SimpleContainer player = container(3, named);
		SimpleContainer chest = container(3, new ItemStack(Items.OAK_FENCE, 64));
		assertFailureUnchanged(player, chest, 64, 1, true, "currency");
		player.setItem(1, new ItemStack(Items.EMERALD, 1));
		require(exchange(player, chest, 64, 1, true, false, new ArrayList<>()) == null, "ordinary currency still usable beside named currency");
		require(ItemStack.matches(player.getItem(0), named), "named currency preserved exactly");
		ItemStack namedStock = new ItemStack(Items.OAK_FENCE, 64);
		namedStock.set(DataComponents.CUSTOM_NAME, Component.literal("Special fence"));
		player = container(3, new ItemStack(Items.EMERALD, 1));
		chest = container(3, namedStock);
		assertFailureUnchanged(player, chest, 64, 1, true, "stock");
	}

	private static void respectsSmallStackLimits() {
		SimpleContainer player = container(1, new ItemStack(Items.EMERALD, 2));
		List<ItemStack> drops = new ArrayList<>();
		require(ShopInventory.trade(player, 1, null, offer(Items.SNOWBALL, 40), offer(Items.EMERALD, 1), true, true, drops::add) == null,
			"small-stack item trade succeeds");
		require(drops.stream().mapToInt(ItemStack::getCount).sum() == 40 && drops.stream().allMatch(stack -> stack.getCount() <= 16),
			"snowball drops obey their stack limit");
	}

	private static void excludesEquipmentSlots() {
		SimpleContainer player = container(2, new ItemStack(Items.STONE, 64), new ItemStack(Items.EMERALD, 1));
		String error = ShopInventory.trade(player, 1, null, offer(Items.OAK_FENCE, 64), offer(Items.EMERALD, 1), true, true, stack -> { });
		require(error != null && count(player, Items.EMERALD) == 1, "slots outside ordinary inventory are never consumed");
	}

	private static void resolvesKnownPlayerNames() {
		NameAndId alex = new NameAndId(UUID.randomUUID(), "Alex");
		NameAndId alexander = new NameAndId(UUID.randomUUID(), "AlexanderLong");
		NameAndId alexandria = new NameAndId(UUID.randomUUID(), "AlexandriaLong");
		List<NameAndId> known = List.of(alex, alexander, alexandria);
		require(ShopPlayers.resolveKnown(known, " aLEX ").id().equals(alex.id()), "exact owner wins over prefixes and ignores case");
		require(ShopPlayers.resolveKnown(known, "alexande").id().equals(alexander.id()), "unique truncated owner resolves UUID");
		for (String input : List.of("alexan", "unseen", "al", "[Server]", "AlexndrLong")) {
			boolean rejected = false;
			try { ShopPlayers.resolveKnown(known, input); } catch (IllegalArgumentException expected) { rejected = true; }
			require(rejected, "owner resolution rejects ambiguity, missing players and unsafe guesses: " + input);
		}
		List<NameAndId> cached = ShopPlayers.readCache(new StringReader("[{\"name\":\"Alex\",\"uuid\":\"" + alex.id()
			+ "\"},{\"name\":\"broken\",\"uuid\":\"invalid\"},{\"name\":\"OldAlex\",\"uuid\":\"" + alex.id() + "\"}]"));
		require(cached.size() == 1 && cached.getFirst().equals(alex), "cache tolerates corrupt entries and keeps newest known UUID name");
	}

	private static void assertFailureUnchanged(final SimpleContainer player, final SimpleContainer chest,
			final int goods, final int price, final boolean buying, final String messagePart) {
		List<ItemStack> playerBefore = player.getItems().stream().map(ItemStack::copy).toList();
		List<ItemStack> chestBefore = chest.getItems().stream().map(ItemStack::copy).toList();
		List<ItemStack> drops = new ArrayList<>();
		String error = exchange(player, chest, goods, price, buying, false, drops);
		require(error != null && error.contains(messagePart), "correct failure reported: " + messagePart);
		require(ItemStack.listMatches(playerBefore, player.getItems()), "failed trade preserves player inventory");
		require(ItemStack.listMatches(chestBefore, chest.getItems()), "failed trade preserves chest inventory");
		require(drops.isEmpty(), "failed trade drops nothing");
	}

	private static String exchange(final SimpleContainer player, final SimpleContainer chest, final int goods,
			final int price, final boolean buying, final boolean serverShop, final List<ItemStack> drops) {
		return ShopInventory.trade(player, player.getContainerSize(), chest, offer(Items.OAK_FENCE, goods),
			offer(Items.EMERALD, price), buying, serverShop, drops::add);
	}

	private static ShopItems.Offer offer(final Item item, final int count) { return new ShopItems.Offer(item, count); }
	private static SimpleContainer container(final int size, final ItemStack... stacks) {
		SimpleContainer result = new SimpleContainer(size);
		for (int slot = 0; slot < stacks.length; slot++) result.setItem(slot, stacks[slot].copy());
		return result;
	}
	private static int count(final SimpleContainer container, final Item item) {
		return container.getItems().stream().filter(stack -> stack.getItem() == item).mapToInt(ItemStack::getCount).sum();
	}
	private static void require(final boolean condition, final String message) {
		checks++;
		if (!condition) throw new AssertionError(message);
	}
}
