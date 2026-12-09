package com.thenathe.vanillaplus.client.stonecutter;

/**
 * The widths of a roomier stonecutter screen. The recipe panel gains whole columns of recipes; the input slot keeps
 * its place on the left, the output slot moves right with the panel, and the inventory stays centred.
 */
public final class StonecutterLayout {
    public static final int VANILLA_COLUMNS = 4;
    public static final int MAX_COLUMNS = 9;
    public static final int VANILLA_WIDTH = 176;
    public static final int COLUMN_WIDTH = 16;
    /** Room kept free on each side of the screen. */
    private static final int SCREEN_MARGIN = 8;
    /** The part of vanilla's width that isn't recipe columns. */
    private static final int FIXED_WIDTH = VANILLA_WIDTH - VANILLA_COLUMNS * COLUMN_WIDTH;

    private StonecutterLayout() {
    }

    /** As many recipe columns as fit in a screen this wide, at least vanilla's four. */
    public static int columns(int screenWidth) {
        int fitting = (screenWidth - 2 * SCREEN_MARGIN - FIXED_WIDTH) / COLUMN_WIDTH;
        return Math.clamp(fitting, VANILLA_COLUMNS, MAX_COLUMNS);
    }

    public static int imageWidth(int columns) {
        return FIXED_WIDTH + columns * COLUMN_WIDTH;
    }

    /** How much wider than vanilla the screen is. */
    public static int extraWidth(int columns) {
        return imageWidth(columns) - VANILLA_WIDTH;
    }
}
