package com.thenathe.vanillaplus.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.thenathe.vanillaplus.features.AnvilLimit;
import com.thenathe.vanillaplus.features.AnvilOperations;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.ItemCombinerMenuSlotDefinition;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Elytra attaching, penalty reset and the no-penalty repair rule, see {@link AnvilOperations}, and results at any price, see
 * {@link AnvilLimit}.
 */
@Mixin(AnvilMenu.class)
public abstract class AnvilMenuMixin extends ItemCombinerMenu {
    @Shadow @Final private DataSlot cost;
    @Shadow private int repairItemCountCost;
    @Shadow private boolean onlyRenaming;
    @Unique private boolean vanillaPlus$extraOperation;

    protected AnvilMenuMixin(@Nullable MenuType<?> type, int containerId, Inventory inventory, ContainerLevelAccess access,
                             ItemCombinerMenuSlotDefinition definition) {
        super(type, containerId, inventory, access, definition);
    }

    @Inject(method = "createResult", at = @At("HEAD"), cancellable = true)
    private void vanillaPlus$extraOperations(CallbackInfo callback) {
        vanillaPlus$extraOperation = false;
        ItemStack input = inputSlots.getItem(0);
        ItemStack addition = inputSlots.getItem(1);
        AnvilOperations.Operation operation = AnvilOperations.match(input, addition, player.registryAccess());
        if (operation != null) {
            vanillaPlus$extraOperation = true;
            onlyRenaming = false;
            // Vanilla's onTake uses up this many of the right-hand item: one elytra or one netherite scrap.
            repairItemCountCost = 1;
            cost.set(operation.cost());
            resultSlots.setItem(0, operation.result());
            broadcastChanges();
            callback.cancel();
        } else if (AnvilOperations.blocksVanilla(addition)) {
            resultSlots.setItem(0, ItemStack.EMPTY);
            cost.set(0);
            callback.cancel();
        }
    }

    /** The extra operations may be set to cost nothing, which vanilla's "cost above 0" check would refuse. */
    @Inject(method = "mayPickup", at = @At("HEAD"), cancellable = true)
    private void vanillaPlus$allowFreeOperations(Player player, boolean hasItem, CallbackInfoReturnable<Boolean> callback) {
        if (vanillaPlus$extraOperation) {
            callback.setReturnValue(player.hasInfiniteMaterials() || player.experienceLevel >= cost.get());
        }
    }

    @WrapOperation(method = "createResult", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/inventory/AnvilMenu;calculateIncreasedRepairCost(I)I"))
    private int vanillaPlus$noRepairPenalty(int baseCost, Operation<Integer> original,
                                            @Local ItemEnchantments.Mutable combined) {
        ItemStack input = inputSlots.getItem(0);
        if (AnvilOperations.skipsRepairPenalty(input, inputSlots.getItem(1), combined, repairItemCountCost)) {
            return AnvilOperations.currentRepairCost(input);
        }
        return original.call(baseCost);
    }

    /**
     * Vanilla's second question whether the player is in creative decides if a price from 40 levels on is refused; the
     * first one, about enchantments that don't fit the item, stays as it is.
     */
    @ModifyExpressionValue(method = "createResult", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;hasInfiniteMaterials()Z", ordinal = 1))
    private boolean vanillaPlus$allowAnyPrice(boolean inCreative) {
        return inCreative || AnvilLimit.isLifted(player, inputSlots.getItem(0));
    }
}
