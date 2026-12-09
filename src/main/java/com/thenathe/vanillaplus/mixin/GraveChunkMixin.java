package com.thenathe.vanillaplus.mixin;

import com.thenathe.vanillaplus.graves.Graves;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The last line of protection for graves: every block change passes through here, so commands, other mods and
 * anything the narrower checks miss can't replace a grave block. The change is refused as if nothing happened,
 * and players are sent the grave again in case their client already showed the change.
 */
@Mixin(LevelChunk.class)
abstract class GraveChunkMixin {
    @Shadow
    @Final
    private Level level;

    @Inject(method = "setBlockState", at = @At("HEAD"), cancellable = true)
    private void vanillaPlus$keepGraves(BlockPos pos, BlockState state, int flags, CallbackInfoReturnable<BlockState> callback) {
        if (level instanceof ServerLevel serverLevel && Graves.isProtected(serverLevel, pos)) {
            serverLevel.getChunkSource().blockChanged(pos);
            callback.setReturnValue(null);
        }
    }
}
