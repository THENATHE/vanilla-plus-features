package com.thenathe.vanillaplus.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ServerPlayer.class)
public interface ShoulderReleaseAccessor {
    @Invoker("respawnEntityOnShoulder")
    void vanillaPlus$releaseShoulderEntity(CompoundTag entity);

    @Invoker("setShoulderEntityLeft")
    void vanillaPlus$setLeftShoulder(CompoundTag entity);

    @Invoker("setShoulderEntityRight")
    void vanillaPlus$setRightShoulder(CompoundTag entity);
}
