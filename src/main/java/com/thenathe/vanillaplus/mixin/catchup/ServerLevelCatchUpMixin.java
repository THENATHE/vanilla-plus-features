package com.thenathe.vanillaplus.mixin.catchup;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.thenathe.vanillaplus.catchup.CatchUp;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.clock.ClockTimeMarker;
import net.minecraft.world.clock.ServerClockManager;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Time keeps passing: notes each chunk's random ticks, and the night players sleep through. */
@Mixin(ServerLevel.class)
abstract class ServerLevelCatchUpMixin {
    @Inject(method = "tickChunk", at = @At("HEAD"))
    private void vanillaPlus$noteChunkTick(LevelChunk chunk, int tickSpeed, CallbackInfo callback) {
        CatchUp.chunkTicked((ServerLevel) (Object) this, chunk);
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/clock/ServerClockManager;moveToTimeMarker(Lnet/minecraft/core/Holder;Lnet/minecraft/resources/ResourceKey;)Lnet/minecraft/world/clock/ServerClockManager$MoveResult;"))
    private ServerClockManager.MoveResult vanillaPlus$countSleptNight(ServerClockManager clocks, Holder<WorldClock> clock,
                                                                      ResourceKey<ClockTimeMarker> marker,
                                                                      Operation<ServerClockManager.MoveResult> original) {
        ServerClockManager.ServerClockInstance instance = clocks.getInstance(clock);
        long before = instance.totalTicks();
        ServerClockManager.MoveResult result = original.call(clocks, clock, marker);
        CatchUp.nightSlept((ServerLevel) (Object) this, instance.totalTicks() - before, instance.rate());
        return result;
    }
}
