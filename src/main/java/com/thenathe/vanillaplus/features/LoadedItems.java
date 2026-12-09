package com.thenathe.vanillaplus.features;

import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.MapLike;
import com.mojang.serialization.RecordBuilder;
import java.util.function.BiFunction;
import java.util.stream.Stream;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;

/**
 * Changes made to items as they are read from a save: Armored Elytra items are imported, and armored chestplates
 * get the look the current settings call for, so ones made before 1.0.2 get their icon wherever they are.
 *
 * <p>Item stacks and item templates (the form bundles and containers store their contents in) are decoded through
 * codecs wrapped here. That reaches every place items are kept: inventories, ender chests, containers, shulker
 * boxes and bundles at any depth, item frames, armor stands and dropped items, including chests no one has opened.
 */
public final class LoadedItems {
    /** Imports done on each thread, so a chunk can tell whether loading it changed anything that must be saved. */
    private static final ThreadLocal<int[]> IMPORTS_ON_THIS_THREAD = ThreadLocal.withInitial(() -> new int[1]);

    private LoadedItems() {
    }

    public static int importsOnThisThread() {
        return IMPORTS_ON_THIS_THREAD.get()[0];
    }

    public static MapCodec<ItemStack> stacks(MapCodec<ItemStack> codec) {
        return changingOnLoad(codec, LoadedItems::load);
    }

    public static MapCodec<ItemStackTemplate> templates(MapCodec<ItemStackTemplate> codec) {
        return changingOnLoad(codec, (template, ops) -> {
            if (template.get(DataComponents.CUSTOM_DATA) == null) {
                return template;
            }
            ItemStack loaded = load(template.create(), ops);
            return ItemStack.matches(loaded, template.create()) ? template : ItemStackTemplate.fromNonEmptyStack(loaded);
        });
    }

    private static ItemStack load(ItemStack stack, DynamicOps<Tag> ops) {
        if (ArmoredElytraImport.isTheirs(stack)) {
            ItemStack imported = ArmoredElytraImport.convert(stack, ops);
            if (imported != stack) {
                IMPORTS_ON_THIS_THREAD.get()[0]++;
            }
            return imported;
        }
        if (stack.has(DataComponents.GLIDER) && ArmoredElytra.isArmored(stack)) {
            ArmoredElytra.updateLook(stack, ops);
        }
        return stack;
    }

    /**
     * Decodes as {@code codec} does, then passes the result through {@code change}. Only while a server runs in
     * this game, and only for decoding with registry access, which every save is read with.
     */
    private static <A> MapCodec<A> changingOnLoad(MapCodec<A> codec, BiFunction<A, DynamicOps<Tag>, A> change) {
        return new MapCodec<>() {
            @Override
            public <T> Stream<T> keys(DynamicOps<T> ops) {
                return codec.keys(ops);
            }

            @Override
            public <T> DataResult<A> decode(DynamicOps<T> ops, MapLike<T> input) {
                DataResult<A> result = codec.decode(ops, input);
                if (!(ops instanceof RegistryOps<T> registryOps) || !ArmoredElytra.serverRunning()) {
                    return result;
                }
                return result.map(value -> change.apply(value, registryOps.withParent(NbtOps.INSTANCE)));
            }

            @Override
            public <T> RecordBuilder<T> encode(A input, DynamicOps<T> ops, RecordBuilder<T> prefix) {
                return codec.encode(input, ops, prefix);
            }

            @Override
            public String toString() {
                return "VanillaPlusLoading[" + codec + "]";
            }
        };
    }
}
