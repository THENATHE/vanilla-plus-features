package com.thenathe.vanillaplus.mixin.hoppers;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Container;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** The parts of vanilla's hopper push that a hopper with modules runs itself (see {@code HopperModules.ejectAroundLocks}). */
@Mixin(HopperBlockEntity.class)
public interface HopperBlockEntityAccessor {
    @Accessor("facing")
    Direction vanillaPlus$facing();

    @Invoker("getAttachedContainer")
    static @Nullable Container vanillaPlus$attachedContainer(Level level, BlockPos pos, HopperBlockEntity hopper) {
        throw new AssertionError();
    }

    @Invoker("isFullContainer")
    static boolean vanillaPlus$isFullContainer(Container container, Direction side) {
        throw new AssertionError();
    }
}
