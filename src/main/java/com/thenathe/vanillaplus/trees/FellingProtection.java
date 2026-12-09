package com.thenathe.vanillaplus.trees;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The one place tree felling asks whether a player may break a block. Every log is checked here before any of the
 * tree comes down, so a tree that reaches into ground the player may not touch is left standing whole.
 *
 * <p>Each log is then broken through the game's normal player break path, which fires the block break events, so a
 * protection mod listening there also sees every log. A claims check that isn't on that path belongs in this method.
 */
public final class FellingProtection {
    private FellingProtection() {
    }

    public static boolean mayBreak(ServerPlayer player, ServerLevel level, BlockPos pos, BlockState state) {
        // Spawn protection and the world border: the checks vanilla makes before a player starts breaking a block.
        if (!level.mayInteract(player, pos)) {
            return false;
        }
        // Adventure mode's "can break" rules.
        return !player.blockActionRestricted(level, pos, player.gameMode.getGameModeForPlayer());
    }
}
