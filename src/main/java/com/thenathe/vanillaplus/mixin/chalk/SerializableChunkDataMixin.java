package com.thenathe.vanillaplus.mixin.chalk;

import com.thenathe.vanillaplus.chalk.legacy.LegacyChunkUpgrade;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.PalettedContainerFactory;
import net.minecraft.world.level.chunk.storage.SerializableChunkData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Original Chalk mark blocks become Vanilla Chalk marks before the chunk's blocks are decoded. */
@Mixin(SerializableChunkData.class)
abstract class SerializableChunkDataMixin {
    @Inject(method = "parse", at = @At("HEAD"))
    private static void vanillaChalk$convertLegacyMarks(LevelHeightAccessor levelHeight, PalettedContainerFactory containerFactory,
                                                       CompoundTag chunkData, CallbackInfoReturnable<SerializableChunkData> callback) {
        LegacyChunkUpgrade.upgrade(chunkData);
    }
}
