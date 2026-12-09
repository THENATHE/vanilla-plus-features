package com.thenathe.vanillaplus.catchup.kind;

import com.thenathe.vanillaplus.catchup.Window;
import com.thenathe.vanillaplus.config.ServerConfig;
import java.util.function.BooleanSupplier;
import net.minecraft.world.level.block.entity.BlockEntity;

/** A kind of block entity that catches up on ticks it missed. */
public interface BlockEntityKind {
    boolean isEnabled(ServerConfig config);

    boolean covers(BlockEntity blockEntity);

    /**
     * Runs the block entity forward by up to {@code ticks}, breaking off when {@code stop} says so, and returns the
     * ticks still to run. A later call with the rest carries on from where the block entity was left.
     */
    long catchUp(Window window, BlockEntity blockEntity, long ticks, BooleanSupplier stop);
}
