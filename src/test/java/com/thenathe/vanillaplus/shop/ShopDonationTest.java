package com.thenathe.vanillaplus.shop;

import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;

import java.util.List;

public final class ShopDonationTest {
	private static int checks;
	private ShopDonationTest() { }

	public static void main(final String[] args) {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(VanillaRegistries.createWorldLookup()).forEach(pending -> pending.apply());
		fillsExistingStacksFirst();
		failuresLeaveBothInventoriesUnchanged();
		preservesComponents();
		respectsLimitsAndSlots();
		System.out.println("Donation regression checks passed: " + checks);
	}

	private static void fillsExistingStacksFirst() {
		SimpleContainer donor = container(4, new ItemStack(Items.EMERALD, 32), new ItemStack(Items.STONE, 64));
		donor.setItem(3, new ItemStack(Items.DIAMOND_HELMET));
		SimpleContainer chest = container(3, ItemStack.EMPTY, new ItemStack(Items.EMERALD, 60));
		require(ShopDonations.donate(donor, 0, chest) == null, "whole selected stack donation succeeds");
		require(chest.getItem(1).getCount() == 64 && chest.getItem(0).getCount() == 28, "partial stacks fill before earlier empty slots");
		require(donor.getItem(0).isEmpty(), "entire held stack removed");
		require(donor.getItem(1).getCount() == 64 && donor.getItem(3).is(Items.DIAMOND_HELMET), "other inventory and equipment slots untouched");
		donor = container(1, new ItemStack(Items.EMERALD, 4));
		chest = container(1, new ItemStack(Items.EMERALD, 60));
		require(ShopDonations.donate(donor, 0, chest) == null && chest.getItem(0).getCount() == 64, "exact remaining capacity accepts gift");
	}

	private static void failuresLeaveBothInventoriesUnchanged() {
		SimpleContainer donor = container(2, new ItemStack(Items.EMERALD, 8), new ItemStack(Items.DIAMOND, 12));
		failureUnchanged(donor, 0, container(1, new ItemStack(Items.STONE, 64)), "room");
		failureUnchanged(donor, 0, container(1, new ItemStack(Items.EMERALD, 60)), "room");
		failureUnchanged(donor, -1, container(1), "Select");
		failureUnchanged(donor, donor.getContainerSize(), container(1), "Select");
		failureUnchanged(container(1), 0, container(1), "Hold");
		failureUnchanged(donor, 0, donor, "unavailable");
		require(ShopDonations.donate(donor, 0, null) != null && donor.getItem(0).getCount() == 8,
			"missing chest cannot consume donation");
	}

	private static void preservesComponents() {
		ItemStack named = new ItemStack(Items.EMERALD, 8);
		named.set(DataComponents.CUSTOM_NAME, Component.literal("For the community"));
		SimpleContainer donor = container(1, named);
		SimpleContainer chest = container(2, new ItemStack(Items.EMERALD, 60));
		require(ShopDonations.donate(donor, 0, chest) == null, "named gifts accepted");
		require(chest.getItem(0).getCount() == 60 && ItemStack.matches(chest.getItem(1), named), "named gift never merged into plain item stack");
		chest = container(1, named.copyWithCount(60));
		donor = container(1, named.copyWithCount(4));
		require(ShopDonations.donate(donor, 0, chest) == null && ItemStack.matches(chest.getItem(0), named.copyWithCount(64)),
			"matching named stacks merge with components intact");
		ItemStack damaged = new ItemStack(Items.DIAMOND_PICKAXE);
		damaged.setDamageValue(81);
		ItemStack filled = new ItemStack(Items.SHULKER_BOX);
		filled.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(named.copy())));
		for (ItemStack gift : List.of(damaged, filled)) {
			donor = container(1, gift);
			chest = container(1);
			require(ShopDonations.donate(donor, 0, chest) == null && ItemStack.matches(chest.getItem(0), gift),
				"damage and nested container data preserved: " + gift.getItem());
		}
	}

	private static void respectsLimitsAndSlots() {
		SimpleContainer donor = container(1, new ItemStack(Items.SNOWBALL, 16));
		SimpleContainer chest = container(2, new ItemStack(Items.SNOWBALL, 15));
		require(ShopDonations.donate(donor, 0, chest) == null && chest.getItem(0).getCount() == 16
			&& chest.getItem(1).getCount() == 15, "small item stack maximum respected");
		SimpleContainer limited = new SimpleContainer(2) {
			@Override public int getMaxStackSize() { return 8; }
		};
		donor = container(1, new ItemStack(Items.EMERALD, 16));
		require(ShopDonations.donate(donor, 0, limited) == null && limited.getItem(0).getCount() == 8
			&& limited.getItem(1).getCount() == 8, "container stack maximum respected");
		SimpleContainer restricted = new SimpleContainer(2) {
			@Override public boolean canPlaceItem(final int slot, final ItemStack stack) { return slot == 1; }
		};
		donor = container(1, new ItemStack(Items.EMERALD, 16));
		require(ShopDonations.donate(donor, 0, restricted) == null && restricted.getItem(0).isEmpty()
			&& restricted.getItem(1).getCount() == 16, "unavailable destination slots skipped");
	}

	private static void failureUnchanged(final SimpleContainer donor, final int selected,
			final SimpleContainer chest, final String message) {
		List<ItemStack> beforeDonor = donor.getItems().stream().map(ItemStack::copy).toList();
		List<ItemStack> beforeChest = chest.getItems().stream().map(ItemStack::copy).toList();
		String error = ShopDonations.donate(donor, selected, chest);
		require(error != null && error.contains(message), "correct donation error: " + message);
		require(ItemStack.listMatches(beforeDonor, donor.getItems()), "failed donation preserves donor");
		require(ItemStack.listMatches(beforeChest, chest.getItems()), "failed donation preserves chest");
	}

	private static SimpleContainer container(final int size, final ItemStack... contents) {
		SimpleContainer result = new SimpleContainer(size);
		for (int slot = 0; slot < contents.length; slot++) result.setItem(slot, contents[slot].copy());
		return result;
	}
	private static void require(final boolean condition, final String message) {
		checks++;
		if (!condition) throw new AssertionError(message);
	}
}
