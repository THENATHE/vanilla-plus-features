package com.thenathe.vanillaplus.features;

import java.util.List;
import net.fabricmc.fabric.api.event.player.PlayerPickItemEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

/**
 * The Turtle Shell Box: a vanilla green shulker box carrying data that says what it is, so players without the mod,
 * hoppers, and everything else that knows shulker boxes treat it as one. The resource pack draws its item by the
 * custom model data string below; without the pack it is a green shulker box with its own name.
 *
 * <p>A placed box remembers its data by itself, as every block entity keeps the components of the item it was placed
 * from. Vanilla leaves that data off when the box is mined or picked, so it is put back here. None of this looks at
 * the feature's switch, which only decides whether the recipe exists: boxes made before stay what they are.
 */
public final class TurtleShellBox {
    public static final String DATA_KEY = "vanilla_plus_features:turtle_shell_box";
    /** The custom model data string the resource pack draws as a turtle's shell. */
    public static final String MODEL = "vanilla_plus_features:turtle_shell_box";
    public static final Item ITEM = Items.DYED_SHULKER_BOX.pick(DyeColor.GREEN);
    public static final Block BLOCK = Blocks.DYED_SHULKER_BOX.pick(DyeColor.GREEN);

    private static final CompoundTag MARKER = new CompoundTag();

    static {
        MARKER.put(DATA_KEY, new CompoundTag());
    }

    private TurtleShellBox() {
    }

    public static void initialize() {
        LootTableEvents.MODIFY_DROPS.register(TurtleShellBox::modifyDrops);
        // A pick that asks for the contents too (Ctrl held) copies the placed box's data anyway.
        PlayerPickItemEvents.BLOCK.register((player, pos, state, includeData) ->
                !includeData && isTurtleShellBox(player.level().getBlockEntity(pos)) ? create() : null);
    }

    /** A new, empty box, the same as the crafting recipe makes. */
    public static ItemStack create() {
        ItemStack stack = new ItemStack(ITEM);
        mark(stack);
        return stack;
    }

    public static Component name() {
        return Component.translatableWithFallback("item.vanilla_plus_features.turtle_shell_box", "Turtle Shell Box");
    }

    public static boolean isTurtleShellBox(ItemStack stack) {
        return stack.is(ITEM) && isMarked(stack.get(DataComponents.CUSTOM_DATA));
    }

    public static boolean isTurtleShellBox(BlockEntity blockEntity) {
        return blockEntity != null && blockEntity.getBlockState().is(BLOCK)
                && isMarked(blockEntity.components().get(DataComponents.CUSTOM_DATA));
    }

    /**
     * What clients are told about a placed box, so those with the mod can draw it as a turtle's shell. Vanilla sends
     * nothing about a shulker box; this holds the marker alone, never the contents.
     */
    public static CompoundTag clientData() {
        CompoundTag tag = new CompoundTag();
        tag.store("components", DataComponentMap.CODEC,
                DataComponentMap.builder().set(DataComponents.CUSTOM_DATA, CustomData.of(MARKER)).build());
        return tag;
    }

    private static boolean isMarked(CustomData data) {
        return data != null && data.matchedBy(MARKER);
    }

    private static void mark(ItemStack stack) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, data -> data.put(DATA_KEY, new CompoundTag()));
        stack.set(DataComponents.ITEM_NAME, name());
        stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(), List.of(MODEL), List.of()));
    }

    /** However the box was broken (by hand, a piston or an explosion), the shulker box it drops is marked again. */
    private static void modifyDrops(Holder<LootTable> table, LootContext context, List<ItemStack> drops) {
        if (isTurtleShellBox(context.getOptional(LootContextParams.BLOCK_ENTITY))) {
            drops.stream().filter(stack -> stack.is(ITEM)).forEach(TurtleShellBox::mark);
        }
    }
}
