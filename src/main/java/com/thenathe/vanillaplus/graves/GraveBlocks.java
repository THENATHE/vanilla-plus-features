package com.thenathe.vanillaplus.graves;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.WallSide;

/**
 * The block a grave is: a mossy stone brick wall with a single low arm and no post.
 *
 * <p>Vanilla never makes that state on its own. A wall's shape logic raises the post whenever one side is connected
 * and the opposite side isn't, so a wall without a post always has two arms in a straight line. No 26.3 structure
 * template or worldgen feature uses mossy stone brick walls at all. The resource pack can therefore draw exactly these
 * states as a gravestone without changing any wall a player built. Without the pack they look like one wall arm
 * and keep that arm's hitbox, so players can still click them.
 */
public final class GraveBlocks {
    public static final Block WALL = Blocks.MOSSY_STONE_BRICK_WALL;

    private GraveBlocks() {
    }

    /** The grave facing {@code facing}: its arm, and the stone the pack draws, sit on that side of the block. */
    public static BlockState state(Direction facing, boolean waterlogged) {
        BlockState state = WALL.defaultBlockState()
                .setValue(WallBlock.UP, false)
                .setValue(WallBlock.NORTH, WallSide.NONE)
                .setValue(WallBlock.EAST, WallSide.NONE)
                .setValue(WallBlock.SOUTH, WallSide.NONE)
                .setValue(WallBlock.WEST, WallSide.NONE)
                .setValue(WallBlock.WATERLOGGED, waterlogged);
        return state.setValue(WallBlock.PROPERTY_BY_DIRECTION.get(facing.getAxis().isHorizontal() ? facing : Direction.NORTH), WallSide.LOW);
    }

    /** True for every state the pack draws as a gravestone, low or tall, dry or waterlogged. */
    public static boolean hasGraveShape(BlockState state) {
        if (!state.is(WALL) || state.getValue(WallBlock.UP)) {
            return false;
        }
        int arms = 0;
        for (var side : WallBlock.PROPERTY_BY_DIRECTION.values()) {
            if (state.getValue(side) != WallSide.NONE) {
                arms++;
            }
        }
        return arms == 1;
    }

    public static boolean waterlogged(BlockState state) {
        return state.getValue(WallBlock.WATERLOGGED);
    }
}
