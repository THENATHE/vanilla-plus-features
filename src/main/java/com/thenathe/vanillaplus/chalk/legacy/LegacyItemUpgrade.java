package com.thenathe.vanillaplus.chalk.legacy;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.MapLike;
import com.mojang.serialization.RecordBuilder;
import com.thenathe.vanillaplus.chalk.item.ChalkItems;
import com.thenathe.vanillaplus.chalk.item.ChalkVariant;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

/**
 * Converts original Chalk items as they are read from a save. Item stacks and item templates are
 * decoded through codecs wrapped by {@link #upgrading}; when one of them meets a {@code chalk:} item
 * ID it rewrites the stack into Vanilla Chalk's form first. This covers every place items are stored:
 * inventories, ender chests, containers, shulker boxes and bundles at any depth, item frames, dropped
 * items and so on. The stack keeps its count, wear, name and every other component.
 */
public final class LegacyItemUpgrade {
    private static final Logger LOGGER = LoggerFactory.getLogger("vanilla_plus_features");
    private static final String CUSTOM_DATA = "minecraft:custom_data";
    private static final Map<ChalkVariant, CompoundTag> COMPONENTS = new ConcurrentHashMap<>();
    private static final AtomicInteger CONVERTED_ITEMS = new AtomicInteger();

    private LegacyItemUpgrade() {
    }

    public static int convertedItems() {
        return CONVERTED_ITEMS.get();
    }

    public static <A> MapCodec<A> upgrading(MapCodec<A> codec) {
        return new MapCodec<>() {
            @Override
            public <T> Stream<T> keys(DynamicOps<T> ops) {
                return codec.keys(ops);
            }

            @Override
            public <T> DataResult<A> decode(DynamicOps<T> ops, MapLike<T> input) {
                return codec.decode(ops, upgrade(ops, input));
            }

            @Override
            public <T> RecordBuilder<T> encode(A input, DynamicOps<T> ops, RecordBuilder<T> prefix) {
                return codec.encode(input, ops, prefix);
            }

            @Override
            public String toString() {
                return "VanillaChalkUpgrading[" + codec + "]";
            }
        };
    }

    static <T> MapLike<T> upgrade(DynamicOps<T> ops, MapLike<T> input) {
        T idValue = input.get("id");
        if (idValue == null) {
            return input;
        }
        String id = ops.getStringValue(idValue).result().orElse(null);
        ChalkVariant variant = LegacyChalk.itemVariant(id);
        if (variant == null) {
            return input;
        }
        CompoundTag ours = componentsFor(variant);
        if (ours == null) {
            return input;
        }

        Map<T, T> stack = new LinkedHashMap<>();
        input.entries().forEach(entry -> stack.put(entry.getFirst(), entry.getSecond()));
        stack.put(ops.createString("id"), ops.createString(BuiltInRegistries.ITEM.getKey(ChalkItems.BASE_ITEM).toString()));
        stack.put(ops.createString("components"), mergeComponents(ops, NbtOps.INSTANCE.convertTo(ops, ours), input.get("components")));
        DataResult<MapLike<T>> upgraded = ops.getMap(ops.createMap(stack));
        if (upgraded.isError()) {
            return input;
        }
        int total = CONVERTED_ITEMS.incrementAndGet();
        if (total == 1) {
            LOGGER.info("Converting original Chalk items to Vanilla Chalk as they load (first: {})", id);
        } else {
            LOGGER.debug("Converted Chalk item {}", id);
        }
        return upgraded.getOrThrow();
    }

    /**
     * Vanilla Chalk's components first, then the stack's own on top, so its wear, name and other
     * data win. Custom data is merged key by key, since the chalk's color lives there.
     */
    private static <T> T mergeComponents(DynamicOps<T> ops, T ours, T existing) {
        if (existing == null) {
            return ours;
        }
        MapLike<T> ourMap = ops.getMap(ours).getOrThrow();
        MapLike<T> theirMap = ops.getMap(existing).result().orElse(null);
        if (theirMap == null) {
            return ours;
        }
        Map<T, T> merged = new LinkedHashMap<>();
        ourMap.entries().forEach(entry -> merged.put(entry.getFirst(), entry.getSecond()));
        T customDataKey = ops.createString(CUSTOM_DATA);
        theirMap.entries().forEach((Pair<T, T> entry) -> {
            if (entry.getFirst().equals(customDataKey)) {
                T ourData = ourMap.get(CUSTOM_DATA);
                merged.put(customDataKey, mergeMaps(ops, entry.getSecond(), ourData));
            } else {
                merged.put(entry.getFirst(), entry.getSecond());
            }
        });
        return ops.createMap(merged);
    }

    /** Adds every entry of {@code additions} to {@code base}; non-map custom data is replaced. */
    private static <T> T mergeMaps(DynamicOps<T> ops, T base, T additions) {
        MapLike<T> baseMap = ops.getMap(base).result().orElse(null);
        if (baseMap == null || additions == null) {
            return additions == null ? base : additions;
        }
        Map<T, T> merged = new LinkedHashMap<>();
        baseMap.entries().forEach(entry -> merged.put(entry.getFirst(), entry.getSecond()));
        ops.getMap(additions).result().ifPresent(map -> map.entries().forEach(entry -> merged.put(entry.getFirst(), entry.getSecond())));
        return ops.createMap(merged);
    }

    /** The component patch of a fresh Vanilla Chalk stick of this variant, in NBT form. */
    private static CompoundTag componentsFor(ChalkVariant variant) {
        return COMPONENTS.computeIfAbsent(variant, key -> {
            DataComponentPatch patch = ChalkItems.create(key).getComponentsPatch();
            Tag tag = DataComponentPatch.CODEC.encodeStart(NbtOps.INSTANCE, patch)
                    .resultOrPartial(error -> LOGGER.error("Couldn't build Vanilla Chalk components for {}: {}", key, error))
                    .orElse(null);
            return tag instanceof CompoundTag compound ? compound : null;
        });
    }
}
