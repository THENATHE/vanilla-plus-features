package com.thenathe.vanillaplus.mixin.trees;

import com.thenathe.vanillaplus.trees.TreeFelling;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** With the drops-at-stump setting, everything a felled tree drops lands at its stump. */
@Mixin(Block.class)
abstract class BlockPopResourceMixin {
    @ModifyVariable(method = "popResource(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/item/ItemStack;)V",
            at = @At("HEAD"), argsOnly = true)
    private static BlockPos vanillaPlus$dropAtStump(BlockPos pos) {
        return TreeFelling.dropPosition(pos);
    }
}
