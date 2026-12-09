package com.thenathe.vanillaplus.mixin.mobcounts;

import com.thenathe.vanillaplus.mobcounts.MobCounts;
import com.thenathe.vanillaplus.mobcounts.NearPlayerMobs;
import java.util.List;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LocalMobCapCalculator;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LocalMobCapCalculator.class)
public abstract class LocalMobCapCalculatorMixin implements NearPlayerMobs {
    @Shadow @Final private ChunkMap chunkMap;
    @Unique private final int[] vanillaPlus$nearPlayers = new int[MobCategory.values().length];

    @Shadow
    private List<ServerPlayer> getPlayersNear(ChunkPos pos) {
        throw new AssertionError();
    }

    /** Vanilla has just looked up (and cached) the players near this mob's chunk; count the mob once if there are any. */
    @Inject(method = "addMob", at = @At("TAIL"))
    private void vanillaPlus$countNearPlayers(ChunkPos pos, MobCategory category, CallbackInfo callback) {
        if (MobCounts.perPlayerMode() && !getPlayersNear(pos).isEmpty()) {
            vanillaPlus$nearPlayers[category.ordinal()]++;
        }
    }

    @Override
    public int vanillaPlus$mobsNearPlayers(MobCategory category) {
        return vanillaPlus$nearPlayers[category.ordinal()];
    }

    @Override
    public ServerLevel vanillaPlus$level() {
        return ((ChunkMapAccessor) chunkMap).vanillaPlus$level();
    }
}
