package com.thenathe.vanillaplus.graves;

import com.thenathe.vanillaplus.config.ServerConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

/**
 * Where a grave goes, following the datapack's placement rules. A grave is a block, so it can't share a spot with
 * another block the way the datapack's entities could; every rule ends on a free spot or gives up, and a player
 * whose grave can't be placed drops their items as usual.
 */
final class GravePlacement {
    private static final int SEARCH_RADIUS = 3;
    /** How far to look for room when the nearest few blocks are all solid, as in a cave-in deep underground. */
    private static final int WIDE_SEARCH_RADIUS = 8;

    private GravePlacement() {
    }

    static BlockPos find(ServerLevel level, Vec3 deathPosition, ServerConfig config) {
        int minY = level.getMinY();
        int maxY = level.getMaxY();
        BlockPos pos = BlockPos.containing(deathPosition);

        // Below the world: lifted back up, or (with the protection off) no grave, as the items would be lost anyway.
        if (pos.getY() < minY) {
            if (!config.graveVoidProtection) {
                return null;
            }
            pos = pos.atY(voidRescueY(level));
        }
        if (pos.getY() > maxY) {
            pos = pos.atY(maxY);
        }

        pos = settle(level, pos, config);
        if (!isFree(level, pos)) {
            pos = config.graveInsideBlocks ? nearestFree(level, pos) : firstFreeAbove(level, pos);
            if (pos == null) {
                return null;
            }
            pos = settle(level, pos, config);
        }

        // In water a grave sinks to the bottom; in lava it rises to the surface.
        if (config.graveWaterProtection && isWater(level, pos)) {
            while (pos.getY() > minY && isWater(level, pos.below()) && isFree(level, pos.below())) {
                pos = pos.below();
            }
        }
        if (config.graveLavaProtection && isLava(level, pos)) {
            BlockPos surface = pos;
            while (surface != null && isLava(level, surface)) {
                surface = surface.getY() < maxY ? surface.above() : null;
            }
            if (surface == null || !isFree(level, surface)) {
                return null;
            }
            pos = surface;
        }
        return pos;
    }

    /** Graves settle on the first block below them, except in the End, where that could be the void. */
    private static BlockPos settle(ServerLevel level, BlockPos pos, ServerConfig config) {
        if (config.graveEndProtection && level.dimension() != Level.END) {
            while (pos.getY() > level.getMinY() && level.getBlockState(pos.below()).isAir()) {
                pos = pos.below();
            }
        }
        return pos;
    }

    /** A few blocks above the bottom of the world, as the datapack does; the End's islands float, so just one. */
    private static int voidRescueY(ServerLevel level) {
        return level.dimension() == Level.END ? level.getMinY() + 1 : level.getMinY() + 5;
    }

    /** Air, fluid or a replaceable plant, with no block entity and inside the world and its border. */
    static boolean isFree(ServerLevel level, BlockPos pos) {
        if (!level.isInWorldBounds(pos) || !level.getWorldBorder().isWithinBounds(pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        if (state.isAir()) {
            return true;
        }
        if (state.hasBlockEntity() || !state.canBeReplaced()) {
            return false;
        }
        FluidState fluid = state.getFluidState();
        return fluid.isEmpty() || fluid.is(FluidTags.WATER) || fluid.is(FluidTags.LAVA);
    }

    private static BlockPos nearestFree(ServerLevel level, BlockPos center) {
        BlockPos near = nearestFree(level, center, SEARCH_RADIUS);
        if (near == null) {
            near = nearestFree(level, center, WIDE_SEARCH_RADIUS);
        }
        return near != null ? near : firstFreeAbove(level, center);
    }

    private static BlockPos nearestFree(ServerLevel level, BlockPos center, int radius) {
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (BlockPos candidate : BlockPos.betweenClosed(center.offset(-radius, -radius, -radius), center.offset(radius, radius, radius))) {
            double distance = candidate.distSqr(center);
            if (distance < bestDistance && candidate.getY() <= topY(level) && isFree(level, candidate)) {
                best = candidate.immutable();
                bestDistance = distance;
            }
        }
        return best;
    }

    /** The highest a grave may go: in a dimension with a ceiling, such as the Nether, never above its roof. */
    private static int topY(ServerLevel level) {
        return level.dimensionType().hasCeiling()
                ? Math.min(level.getMaxY(), level.getMinY() + level.dimensionType().logicalHeight() - 1)
                : level.getMaxY();
    }

    private static BlockPos firstFreeAbove(ServerLevel level, BlockPos start) {
        for (BlockPos pos = start; pos.getY() <= topY(level); pos = pos.above()) {
            if (isFree(level, pos)) {
                return pos;
            }
        }
        return null;
    }

    static boolean isWater(ServerLevel level, BlockPos pos) {
        return level.getFluidState(pos).is(FluidTags.WATER);
    }

    private static boolean isLava(ServerLevel level, BlockPos pos) {
        return level.getFluidState(pos).is(FluidTags.LAVA);
    }
}
