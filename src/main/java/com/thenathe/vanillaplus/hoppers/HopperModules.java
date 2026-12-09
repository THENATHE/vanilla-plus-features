package com.thenathe.vanillaplus.hoppers;

import com.thenathe.vanillaplus.config.ServerConfig;
import java.util.function.BooleanSupplier;
import com.thenathe.vanillaplus.mixin.hoppers.HopperBlockEntityAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Hopper modules: a pull module in slot 3 and a filter module in slot 4 of an ordinary hopper. The mixins on the
 * hopper, its block and its screen call in here; {@link ModuleLayout} holds the slot rules.
 *
 * <p>Everything hooks the narrow questions every transfer asks a container (may this item go into this slot, may it
 * be taken from this one), the hopper's own pushing loop, its item pickup and the comparator reading. A hopper with
 * no module answers each of them from a cached byte and carries on down vanilla's own path. The hopper's on/off
 * state and cooldown stay vanilla's: nothing here reads redstone or sends block updates of its own.
 */
public final class HopperModules {
    /** How much higher than its normal pickup area a pull module reaches: one block, as a hopper minecart does. */
    public static final double PULL_REACH = 1.0;

    /** On the client, whether the connected server has the feature on; set by the client entrypoint. */
    private static volatile BooleanSupplier clientRules = () -> false;

    private HopperModules() {
    }

    public static boolean enabled() {
        return ServerConfig.get().hopperModules;
    }

    public static void setClientRules(BooleanSupplier rules) {
        clientRules = rules;
    }

    /** Whether the player-side slot rules apply to a hopper screen on this side. */
    public static boolean rulesActive(boolean clientSide) {
        return clientSide ? clientRules.getAsBoolean() : enabled();
    }

    /** The layout of any hopper container, the client's screen copy included. */
    public static byte layoutOf(Container hopper) {
        return ModuleLayout.of(HopperModule.of(hopper.getItem(ModuleLayout.PULL_SLOT)) == HopperModule.PULL,
                HopperModule.of(hopper.getItem(ModuleLayout.FILTER_SLOT)) == HopperModule.FILTER);
    }

    /** Whether the module slots of a layout still hold items of the modules' kinds; false means look again. */
    public static boolean stillHolds(Container hopper, byte layout) {
        return (!ModuleLayout.pulls(layout) || HopperModule.mayBeModule(hopper.getItem(ModuleLayout.PULL_SLOT)))
                && (!ModuleLayout.filters(layout) || HopperModule.mayBeModule(hopper.getItem(ModuleLayout.FILTER_SLOT)));
    }

    /** Automation never moves a module into a hopper, so modules can't switch themselves on along a hopper chain. */
    public static boolean refusedByEveryHopper(ItemStack stack) {
        return HopperModule.mayBeModule(stack) && enabled() && HopperModule.of(stack) != null;
    }

    public static boolean automationMayInsert(Container hopper, byte layout, int slot, ItemStack stack) {
        boolean filterItemSet = false;
        boolean matches = false;
        if (ModuleLayout.filters(layout)) {
            ItemStack filter = hopper.getItem(ModuleLayout.FILTER_ITEM_SLOT);
            filterItemSet = !filter.isEmpty();
            matches = filterItemSet && FilterMatch.matches(filter, stack);
        }
        return ModuleLayout.automationMayInsert(layout, slot, filterItemSet, matches);
    }

    /**
     * A pull module's pickup, or null to let vanilla pull from a container above. It collects what vanilla would,
     * then items lying on top of the block above the hopper, through that block as a hopper minecart does.
     */
    public static Boolean pullThroughBlock(Level level, HopperBlockEntity hopper) {
        BlockPos above = hopper.getBlockPos().above();
        if (HopperBlockEntity.getContainerAt(level, above) != null) {
            return null;
        }
        BlockState aboveState = level.getBlockState(above);
        boolean blocked = aboveState.isCollisionShapeFullBlock(level, above) && !aboveState.is(BlockTags.DOES_NOT_BLOCK_HOPPERS);
        if (!blocked) {
            for (ItemEntity item : HopperBlockEntity.getItemsAtAndAbove(level, hopper)) {
                if (HopperBlockEntity.addItem(hopper, item)) {
                    return true;
                }
            }
        }
        AABB reach = hopper.getSuckAabb().move(hopper.getLevelX() - 0.5, hopper.getLevelY() - 0.5 + PULL_REACH, hopper.getLevelZ() - 0.5);
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, reach, EntitySelector.ENTITY_STILL_ALIVE)) {
            if (HopperBlockEntity.addItem(hopper, item)) {
                return true;
            }
        }
        return false;
    }

    /**
     * The push of a hopper with modules: vanilla's, one item from the first slot that can give one, except that the
     * modules and the filter item never leave. It runs in place of the game's push, and of any other mod's
     * replacement for it, so the lock holds with mods such as Lithium that move items their own way.
     */
    public static boolean ejectAroundLocks(Level level, BlockPos pos, HopperBlockEntity hopper, byte layout) {
        Container target = HopperBlockEntityAccessor.vanillaPlus$attachedContainer(level, pos, hopper);
        if (target == null) {
            return false;
        }
        Direction side = ((HopperBlockEntityAccessor) hopper).vanillaPlus$facing().getOpposite();
        if (HopperBlockEntityAccessor.vanillaPlus$isFullContainer(target, side)) {
            return false;
        }
        for (int slot = 0; slot < hopper.getContainerSize(); slot++) {
            ItemStack stack = hopper.getItem(slot);
            if (stack.isEmpty() || !ModuleLayout.automationMayTake(layout, slot, stack.getCount())) {
                continue;
            }
            int originalCount = stack.getCount();
            ItemStack left = HopperBlockEntity.addItem(hopper, target, hopper.removeItem(slot, 1), side);
            if (left.isEmpty()) {
                target.setChanged();
                return true;
            }
            stack.setCount(originalCount);
            if (originalCount == 1) {
                hopper.setItem(slot, stack);
            }
        }
        return false;
    }

    /** A comparator reads only the working slots of a hopper with modules, so an empty one reads 0. */
    public static int comparatorSignal(Container hopper, byte layout) {
        float total = 0.0F;
        int working = 0;
        for (int slot = 0; slot < ModuleLayout.SLOTS; slot++) {
            if (ModuleLayout.locked(layout, slot)) {
                continue;
            }
            working++;
            ItemStack stack = hopper.getItem(slot);
            if (!stack.isEmpty()) {
                total += (float) stack.getCount() / hopper.getMaxStackSize(stack);
            }
        }
        return working == 0 ? 0 : Mth.lerpDiscrete(total / working, 0, 15);
    }

    // ---- players ---------------------------------------------------------------------------------------------

    static int moduleSlot(ItemStack stack) {
        HopperModule module = HopperModule.of(stack);
        return module == null ? ModuleLayout.NOT_A_MODULE : module.slot();
    }

    static boolean playerMayPlace(int slot, ItemStack stack) {
        return ModuleLayout.playerMayPlace(moduleSlot(stack), slot);
    }

    static int playerMaxStack(Container hopper, int slot, ItemStack stack, int vanillaMax) {
        return ModuleLayout.playerMaxStack(layoutOf(hopper), moduleSlot(stack), slot, vanillaMax);
    }

    public static boolean lockedForPickAll(Container hopper, int slot) {
        return ModuleLayout.locked(layoutOf(hopper), slot);
    }

    /** For each hopper slot, whether shift-clicking {@code stack} into the hopper may use it. */
    public static boolean[] shiftClickTargets(Container hopper, ItemStack stack) {
        byte layout = layoutOf(hopper);
        int moduleSlot = moduleSlot(stack);
        boolean[] targets = new boolean[ModuleLayout.SLOTS];
        for (int slot = 0; slot < ModuleLayout.SLOTS; slot++) {
            targets[slot] = ModuleLayout.shiftClickTarget(layout, moduleSlot, slot);
        }
        return targets;
    }
}
