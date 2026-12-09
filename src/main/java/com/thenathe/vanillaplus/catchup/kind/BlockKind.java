package com.thenathe.vanillaplus.catchup.kind;

import com.thenathe.vanillaplus.catchup.Window;
import com.thenathe.vanillaplus.config.ServerConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** A kind of block that catches up on random ticks it missed. */
public interface BlockKind {
    /** Whether this kind's own setting has it on. */
    boolean isEnabled(ServerConfig config);

    /** Whether this kind grows blocks of this type. Asked once per block type, not per block. */
    boolean covers(Block block);

    /** Plants are left to Almanac when Almanac catches them up itself. */
    default boolean isPlant() {
        return true;
    }

    /** Whether this block's catch-up can take long and can't be broken off, as a tree growing can't. */
    default boolean isHeavy(BlockState state) {
        return false;
    }

    /** Grows the block at {@code pos} by the time in {@code window}, as staying loaded would have. */
    void catchUp(Window window, BlockPos pos, BlockState state);
}
