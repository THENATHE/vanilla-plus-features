package com.thenathe.vanillaplus.mixin;

import com.thenathe.vanillaplus.features.LoadedItems;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A chunk is only written back to disk once something in it changes. Items imported while its block entities
 * load count as a change, so the next save leaves no Armored Elytra data in the chunk.
 */
@Mixin(LevelChunk.class)
abstract class LevelChunkMixin {
    @Unique
    private int vanillaPlus$importsBeforeLoading;

    @Shadow
    public abstract void markUnsaved();

    @Inject(method = "runPostLoad", at = @At("HEAD"))
    private void vanillaPlus$countBeforePostLoad(CallbackInfo callback) {
        vanillaPlus$importsBeforeLoading = LoadedItems.importsOnThisThread();
    }

    @Inject(method = "runPostLoad", at = @At("RETURN"))
    private void vanillaPlus$saveImportsFromPostLoad(CallbackInfo callback) {
        vanillaPlus$markUnsavedIfImported();
    }

    @Inject(method = "promotePendingBlockEntity", at = @At("HEAD"))
    private void vanillaPlus$countBeforePromotion(BlockPos pos, CompoundTag tag, CallbackInfoReturnable<BlockEntity> callback) {
        vanillaPlus$importsBeforeLoading = LoadedItems.importsOnThisThread();
    }

    @Inject(method = "promotePendingBlockEntity", at = @At("RETURN"))
    private void vanillaPlus$saveImportsFromPromotion(BlockPos pos, CompoundTag tag, CallbackInfoReturnable<BlockEntity> callback) {
        vanillaPlus$markUnsavedIfImported();
    }

    @Unique
    private void vanillaPlus$markUnsavedIfImported() {
        if (LoadedItems.importsOnThisThread() != vanillaPlus$importsBeforeLoading) {
            markUnsaved();
        }
    }
}
