package com.thenathe.vanillaplus.shop;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Resolves vanilla registry IDs without requiring client-side item registration. */
public final class ShopItems {
	public static final int MAX_COUNT = 65_536;
	private static final int MAX_STACKS = 1_024;

	private ShopItems() { }

	public record Offer(Item item, int count) {
		public Offer {
			if (item == null || item == Items.AIR) throw new IllegalArgumentException("Choose a real item.");
			int limit = Math.min(MAX_COUNT, new ItemStack(item).getMaxStackSize() * MAX_STACKS);
			if (count < 1 || count > limit) throw new IllegalArgumentException("The quantity for this item must be between 1 and " + limit + ".");
			if (!"minecraft".equals(BuiltInRegistries.ITEM.getKey(item).getNamespace())) {
				throw new IllegalArgumentException("Shop signs support vanilla Minecraft items.");
			}
		}

		public String id() { return BuiltInRegistries.ITEM.getKey(item).toString(); }
		public String label() { return count + " " + BuiltInRegistries.ITEM.getKey(item).getPath(); }
	}

	public static Offer parse(final String line) {
		String[] parts = line == null ? new String[0] : line.strip().split("\\s+", 2);
		if (parts.length != 2 || !parts[0].matches("[0-9]+")) {
			throw new IllegalArgumentException("Use a quantity and item name, for example: 64 oak_fence.");
		}
		int count;
		try { count = Integer.parseInt(parts[0]); }
		catch (NumberFormatException ex) { throw new IllegalArgumentException("The quantity is too large."); }
		String name = parts[1].strip().toLowerCase(Locale.ROOT).replace(' ', '_');
		Identifier id = Identifier.tryParse(name);
		if (id == null || !"minecraft".equals(id.getNamespace())) {
			throw new IllegalArgumentException("Use a vanilla item name such as oak_fence.");
		}
		if (BuiltInRegistries.ITEM.containsKey(id)) return new Offer(BuiltInRegistries.ITEM.getValue(id), count);
		String prefix = id.getPath();
		if (prefix.length() < 3) throw new IllegalArgumentException("Type at least three letters of the item name.");
		List<Identifier> candidates = BuiltInRegistries.ITEM.keySet().stream()
			.filter(key -> key.getNamespace().equals("minecraft") && key.getPath().startsWith(prefix))
			.sorted(Comparator.comparingInt((Identifier key) -> key.getPath().length()).thenComparing(Identifier::toString))
			.toList();
		if (candidates.isEmpty()) throw new IllegalArgumentException("No item matches '" + prefix + "'.");
		if (candidates.size() > 1 && candidates.get(0).getPath().length() == candidates.get(1).getPath().length()) {
			throw new IllegalArgumentException("That name is ambiguous; type more of it (" + candidates.get(0).getPath()
				+ " or " + candidates.get(1).getPath() + ").");
		}
		return new Offer(BuiltInRegistries.ITEM.getValue(candidates.get(0)), count);
	}
}
