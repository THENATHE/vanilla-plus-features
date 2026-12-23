package com.thenathe.vanillaplus.client.mixin;

import com.thenathe.vanillaplus.features.AnvilLimit;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.ItemCombinerMenuSlotDefinition;
import net.minecraft.world.inventory.MenuType;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Only clients are sent a price this way; see {@link AnvilLimit#receivedPrice}. */
@Mixin(AnvilMenu.class)
abstract class AnvilMenuPriceMixin extends ItemCombinerMenu {
    @Shadow @Final private DataSlot cost;

    protected AnvilMenuPriceMixin(@Nullable MenuType<?> type, int containerId, Inventory inventory, ContainerLevelAccess access,
                                  ItemCombinerMenuSlotDefinition definition) {
        super(type, containerId, inventory, access, definition);
    }

    /** The price is the anvil's only number. */
    @Override
    public void setData(int id, int value) {
        super.setData(id, AnvilLimit.receivedPrice(value, cost.get()));
    }
}
