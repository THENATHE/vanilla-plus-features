package com.thenathe.vanillaplus.mixin.catchup;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BambooSaplingBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** A bamboo shoot's own growth step: the first stalk on top of it. */
@Mixin(BambooSaplingBlock.class)
public interface BambooSaplingBlockAccessor {
    @Invoker("growBamboo")
    void vanillaPlus$growBamboo(Level level, BlockPos pos);
}
