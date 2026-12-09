package com.thenathe.vanillaplus.features;

import com.thenathe.vanillaplus.config.ServerConfig;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Prediction;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;

/**
 * Amethyst Curse Cleanser 1.0.1: an amethyst shard lifts Curse of Binding and Curse of Vanishing from gear,
 * keeps every other enchantment and all other item data, and gives back one echo shard.
 */
public final class CurseCleansing {
	private CurseCleansing() {
	}

	public static boolean enabled() {
		return ServerConfig.get().curseCleanser;
	}

	public static boolean isAmethystShard(final ItemStack stack) {
		return stack.is(Items.AMETHYST_SHARD);
	}

	public static boolean isEligibleCursedGear(final ItemStack stack) {
		if (stack.isEmpty() || !isGear(stack)) {
			return false;
		}

		return EnchantmentHelper.getEnchantmentsForCrafting(stack)
			.entrySet()
			.stream()
			.anyMatch(entry -> isRemovableCurse(entry.getKey()));
	}

	public static ItemStack createCleansedCopy(final ItemStack stack) {
		if (!isEligibleCursedGear(stack)) {
			return ItemStack.EMPTY;
		}

		ItemStack result = stack.copyWithCount(1);
		EnchantmentHelper.updateEnchantments(result, enchantments -> enchantments.removeIf(CurseCleansing::isRemovableCurse));
		return result;
	}

	public static Match findGrindstoneMatch(final ItemStack first, final ItemStack second) {
		if (!enabled()) {
			return null;
		}

		if (isEligibleCursedGear(first) && isAmethystShard(second)) {
			return new Match(0, 1);
		}

		if (isAmethystShard(first) && isEligibleCursedGear(second)) {
			return new Match(1, 0);
		}

		return null;
	}

	public static boolean matchesSmithingInputs(final Container inputs) {
		return enabled()
			&& inputs.getItem(0).isEmpty()
			&& isEligibleCursedGear(inputs.getItem(1))
			&& isAmethystShard(inputs.getItem(2));
	}

	public static void consumeAndReward(final Container inputs, final int gearSlot, final int shardSlot, final Player player) {
		inputs.removeItem(gearSlot, 1);
		inputs.removeItem(shardSlot, 1);
		// placeItemBackInInventory drops the echo shard at the player's feet when the inventory is full.
		player.getInventory().placeItemBackInInventory(new ItemStack(Items.ECHO_SHARD), Prediction.SERVER_ONLY);
	}

	private static boolean isGear(final ItemStack stack) {
		return stack.isDamageableItem()
			|| stack.has(DataComponents.TOOL)
			|| stack.has(DataComponents.WEAPON)
			|| stack.has(DataComponents.EQUIPPABLE);
	}

	private static boolean isRemovableCurse(final Holder<Enchantment> enchantment) {
		return enchantment.is(Enchantments.BINDING_CURSE) || enchantment.is(Enchantments.VANISHING_CURSE);
	}

	public record Match(int gearSlot, int shardSlot) {
	}
}
