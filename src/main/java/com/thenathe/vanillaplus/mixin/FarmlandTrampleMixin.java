package com.thenathe.vanillaplus.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.thenathe.vanillaplus.features.CropTrampling;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Farmland that is landed on stays farmland under Feather Falling; see {@link CropTrampling}. Drying out is unchanged. */
@Mixin(FarmlandBlock.class)
public abstract class FarmlandTrampleMixin {
    @WrapWithCondition(method = "fallOn", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/FarmlandBlock;turnToBaseBlock(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)V"))
    private boolean vanillaPlus$keepFarmland(FarmlandBlock block, Entity entity, BlockState state, Level level, BlockPos pos) {
        return !CropTrampling.isPrevented(entity);
    }
}
