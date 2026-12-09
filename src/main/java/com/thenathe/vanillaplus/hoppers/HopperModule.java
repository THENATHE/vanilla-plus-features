package com.thenathe.vanillaplus.hoppers;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.ItemLore;

/**
 * The two hopper modules. Each is a vanilla banner pattern with its pattern taken away, so it places nothing, has no
 * use and fits no loom or recipe, and with a custom data entry that says which module it is. Vanilla Chalk uses the
 * flower pattern; these use two others.
 *
 * <p>The resource pack picks each module's own icon by its custom model data string. Without the pack the item
 * draws as its plain banner pattern, with a glint and its own name, never as the missing texture.
 */
public enum HopperModule {
    PULL("pull", Items.GLOBE_BANNER_PATTERN, ModuleLayout.PULL_SLOT, "Pull Module",
            List.of("Hopper slot 3: picks up items lying on", "the block above the hopper")),
    FILTER("filter", Items.BORDURE_INDENTED_BANNER_PATTERN, ModuleLayout.FILTER_SLOT, "Filter Module",
            List.of("Hopper slot 4: only items matching the", "one in slot 5 may enter the hopper"));

    public static final String DATA_KEY = "vanilla_plus_features:hopper_module";
    public static final int DATA_VERSION = 1;
    /** Modules stack in chests and inventories; a hopper slot takes one. */
    public static final int MAX_STACK_SIZE = 16;

    private final String id;
    private final Item base;
    private final int slot;
    private final String name;
    private final List<String> lore;
    private final CompoundTag marker;

    HopperModule(String id, Item base, int slot, String name, List<String> lore) {
        this.id = id;
        this.base = base;
        this.slot = slot;
        this.name = name;
        this.lore = lore;
        CompoundTag kind = new CompoundTag();
        kind.putString("kind", id);
        this.marker = new CompoundTag();
        this.marker.put(DATA_KEY, kind);
    }

    public String id() {
        return id;
    }

    /** The hopper slot (0 to 4) this module works in. */
    public int slot() {
        return slot;
    }

    /** The custom model data string the resource pack picks this module's icon by. */
    public String modelKey() {
        return "vanilla_plus_features:" + id + "_module";
    }

    /** The module {@code stack} is, or null for anything else. */
    public static HopperModule of(ItemStack stack) {
        for (HopperModule module : values()) {
            if (stack.is(module.base)) {
                CustomData data = stack.get(DataComponents.CUSTOM_DATA);
                return data != null && data.matchedBy(module.marker) ? module : null;
            }
        }
        return null;
    }

    /** A cheap first test: only items of the two base kinds can be modules. */
    public static boolean mayBeModule(ItemStack stack) {
        return stack.is(PULL.base) || stack.is(FILTER.base);
    }

    /** A new module, the same as the crafting recipe makes. */
    public ItemStack create() {
        ItemStack stack = new ItemStack(base);
        CompoundTag data = new CompoundTag();
        data.putString("kind", id);
        // A byte, as the recipe's JSON number becomes one, so crafted and made modules stack together.
        data.putByte("version", (byte) DATA_VERSION);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.put(DATA_KEY, data));
        stack.remove(DataComponents.PROVIDES_BANNER_PATTERNS);
        stack.set(DataComponents.MAX_STACK_SIZE, MAX_STACK_SIZE);
        stack.set(DataComponents.ITEM_NAME, Component.translatableWithFallback("item.vanilla_plus_features." + id + "_module", name));
        stack.set(DataComponents.LORE, new ItemLore(loreLines()));
        stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(), List.of(modelKey()), List.of()));
        return stack;
    }

    private List<Component> loreLines() {
        List<Component> lines = new ArrayList<>(lore.size());
        for (int line = 0; line < lore.size(); line++) {
            String key = "item.vanilla_plus_features." + id + "_module.lore." + (line + 1);
            lines.add(Component.translatableWithFallback(key, lore.get(line))
                    .withStyle(style -> style.withColor(ChatFormatting.GRAY).withItalic(false)));
        }
        return lines;
    }
}
