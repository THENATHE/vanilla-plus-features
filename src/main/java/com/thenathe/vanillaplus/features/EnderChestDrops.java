package com.thenathe.vanillaplus.features;

import com.thenathe.vanillaplus.config.ServerConfig;
import java.util.List;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Ender chests drop themselves when mined without Silk Touch, instead of eight obsidian. The drop list is changed
 * as the block breaks, so the setting applies at once without a datapack reload.
 */
public final class EnderChestDrops {
    private static final Identifier ENDER_CHEST_TABLE = Identifier.withDefaultNamespace("blocks/ender_chest");

    private EnderChestDrops() {
    }

    public static void initialize() {
        LootTableEvents.MODIFY_DROPS.register(EnderChestDrops::modifyDrops);
    }

    private static void modifyDrops(Holder<LootTable> table, LootContext context, List<ItemStack> drops) {
        if (!ServerConfig.get().enderChestSelfDrop
                || table.unwrapKey().map(key -> !key.identifier().equals(ENDER_CHEST_TABLE)).orElse(true)
                || drops.stream().anyMatch(stack -> stack.is(Items.ENDER_CHEST))) {
            return;
        }
        if (drops.removeIf(stack -> stack.is(Items.OBSIDIAN))) {
            drops.add(new ItemStack(Items.ENDER_CHEST));
        }
    }
}
