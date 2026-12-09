package com.thenathe.vanillaplus.mixin.chalk;

import com.thenathe.vanillaplus.chalk.Chalk;
import com.thenathe.vanillaplus.chalk.mark.MarkDisplays;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.PlayerChunkSender;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Marks follow their chunk to and from each player. */
@Mixin(PlayerChunkSender.class)
abstract class PlayerChunkSenderMixin {
    @Inject(method = "sendChunk", at = @At("TAIL"))
    private static void vanillaChalk$sendMarks(ServerGamePacketListenerImpl connection, ServerLevel level, LevelChunk chunk, CallbackInfo callback) {
        if (Chalk.enabled()) {
            MarkDisplays.sendChunk(connection.player, level, chunk);
        }
    }

    @Inject(method = "dropChunk", at = @At("HEAD"))
    private void vanillaChalk$forgetMarks(ServerPlayer player, ChunkPos pos, CallbackInfo callback) {
        if (Chalk.enabled()) {
            MarkDisplays.forgetChunk(player, player.level(), pos);
        }
    }
}
