package com.thenathe.vanillaplus.protection.field;

import com.thenathe.vanillaplus.protection.config.FieldDefinition;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.Block;

import java.util.List;

public final class StoneItems {
	private static final String FIELD_KEY = "preciousstones_field";

	private StoneItems() {
	}

	public static ItemStack create(final FieldDefinition definition, final int count) {
		Identifier blockId = Identifier.parse(definition.block);
		Block block = BuiltInRegistries.BLOCK.getValue(blockId);
		Item item = block.asItem();
		ItemStack stack = new ItemStack(item, Math.max(1, count));
		stack.set(DataComponents.CUSTOM_NAME, Component.literal(definition.title));
		stack.set(DataComponents.LORE, new ItemLore(List.of(
			Component.literal("Creates a " + definition.title + " field"),
			Component.literal("Radius " + definition.radius + ", height " + (definition.fullHeight ? "world" : definition.effectiveHeight())),
			Component.literal("Horizontal addition: +" + definition.radiusIncreasePerAdditionalStone + " radius"),
			Component.literal("Vertical addition: +" + definition.radius + " above and below")
		)));
		stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		CompoundTag tag = new CompoundTag();
		tag.putString(FIELD_KEY, definition.normalizedId());
		stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
		return stack;
	}

	public static String fieldId(final ItemStack stack) {
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		return data == null ? "" : data.copyTag().getStringOr(FIELD_KEY, "");
	}
}
