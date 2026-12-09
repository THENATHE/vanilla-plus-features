package com.thenathe.vanillaplus.mixin.chalk;

import com.thenathe.vanillaplus.chalk.Chalk;
import com.thenathe.vanillaplus.chalk.mark.MarkCleanup;
import com.thenathe.vanillaplus.chalk.mark.Marks;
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

/** Every block change in a loaded chunk, whatever made it, so marks can react to their surroundings. */
@Mixin(LevelChunk.class)
abstract class LevelChunkMixin {
    @Shadow
    @Final
    Level level;

    @Inject(method = "setBlockState", at = @At("HEAD"))
    private void vanillaChalk$noteBlockChange(BlockPos pos, BlockState state, int flags, CallbackInfoReturnable<BlockState> callback) {
        if (Chalk.enabled() && level instanceof ServerLevel serverLevel && serverLevel.getServer().isSameThread()
                && Marks.nearAnyMark(serverLevel, (LevelChunk) (Object) this, pos)) {
            MarkCleanup.blockChanged(serverLevel, pos);
        }
    }
}
