package com.thenathe.vanillaplus.client.advancements;

import com.thenathe.vanillaplus.client.ClientConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;

/**
 * A roomier advancements screen: the window grows to fill the game window, less room for the title, the Done
 * button and the tabs around it, and never shrinks below vanilla's size. Vanilla's screen code reads its fixed
 * sizes from here instead (see the advancement mixins), and the frame is vanilla's own window texture stretched
 * along its edges.
 */
public final class RoomyAdvancements {
    public static final int VANILLA_INSIDE_WIDTH = 234;
    public static final int VANILLA_INSIDE_HEIGHT = 113;
    /** The frame around the inside: 9 pixels each side, an 18-pixel title bar on top and 9 below. */
    private static final int BORDER_LEFT = 9;
    private static final int BORDER_RIGHT = 9;
    private static final int BORDER_TOP = 18;
    private static final int BORDER_BOTTOM = 9;
    /** How far tabs stand out from the frame, and the gap kept from the window's edge. */
    private static final int TAB_DEPTH = 28;
    private static final int EDGE_GAP = 4;
    /** Tabs sit this far inside the frame's right and bottom edges, as in vanilla. */
    private static final int TAB_OVERLAP = 4;

    private static final Identifier WINDOW = Identifier.withDefaultNamespace("textures/gui/advancements/window.png");
    private static final int WINDOW_TEXTURE_SIZE = 256;
    private static final int VANILLA_FRAME_WIDTH = VANILLA_INSIDE_WIDTH + BORDER_LEFT + BORDER_RIGHT;
    private static final int VANILLA_FRAME_HEIGHT = VANILLA_INSIDE_HEIGHT + BORDER_TOP + BORDER_BOTTOM;
    /** Corner pieces copied as they are; everything between them is stretched. Large enough for the inner shading. */
    private static final int CORNER_WIDTH = 14;
    private static final int CORNER_TOP = 22;
    private static final int CORNER_BOTTOM = 14;

    private static int insideWidth = VANILLA_INSIDE_WIDTH;
    private static int insideHeight = VANILLA_INSIDE_HEIGHT;

    private RoomyAdvancements() {
    }

    public static boolean enabled() {
        return ClientConfig.get().roomyAdvancements;
    }

    /** Sizes the window for a screen of this size with a title and footer this tall. */
    public static void fit(int screenWidth, int screenHeight, int headerHeight, int footerHeight) {
        if (!enabled()) {
            insideWidth = VANILLA_INSIDE_WIDTH;
            insideHeight = VANILLA_INSIDE_HEIGHT;
            return;
        }
        insideWidth = insideSize(screenWidth, 2 * (TAB_DEPTH + EDGE_GAP), BORDER_LEFT + BORDER_RIGHT, VANILLA_INSIDE_WIDTH);
        insideHeight = insideSize(screenHeight, headerHeight + footerHeight + 2 * TAB_DEPTH, BORDER_TOP + BORDER_BOTTOM,
                VANILLA_INSIDE_HEIGHT);
    }

    /** The inside size that fits {@code available} after margins and borders, never below vanilla's. */
    static int insideSize(int available, int margins, int borders, int vanillaSize) {
        return Math.max(vanillaSize, available - margins - borders);
    }

    public static int insideWidth() {
        return insideWidth;
    }

    public static int insideHeight() {
        return insideHeight;
    }

    public static int frameWidth() {
        return insideWidth + BORDER_LEFT + BORDER_RIGHT;
    }

    public static int frameHeight() {
        return insideHeight + BORDER_TOP + BORDER_BOTTOM;
    }

    /** Where right-hand tabs start, measured from the frame's left edge. */
    public static int rightTabX() {
        return frameWidth() - TAB_OVERLAP;
    }

    /** Where tabs below start, measured from the frame's top edge. */
    public static int lowerTabY() {
        return frameHeight() - TAB_OVERLAP;
    }

    /** Draws the window frame at this size: corners as they are, edges stretched between them. */
    public static void extractFrame(GuiGraphicsExtractor graphics, int left, int top) {
        int width = frameWidth();
        int height = frameHeight();
        int middleWidth = width - 2 * CORNER_WIDTH;
        int middleHeight = height - CORNER_TOP - CORNER_BOTTOM;
        int sourceMiddleWidth = VANILLA_FRAME_WIDTH - 2 * CORNER_WIDTH;
        int sourceMiddleHeight = VANILLA_FRAME_HEIGHT - CORNER_TOP - CORNER_BOTTOM;
        int right = left + width - CORNER_WIDTH;
        int bottom = top + height - CORNER_BOTTOM;
        int sourceRight = VANILLA_FRAME_WIDTH - CORNER_WIDTH;
        int sourceBottom = VANILLA_FRAME_HEIGHT - CORNER_BOTTOM;

        // Corners.
        piece(graphics, left, top, CORNER_WIDTH, CORNER_TOP, 0, 0, CORNER_WIDTH, CORNER_TOP);
        piece(graphics, right, top, CORNER_WIDTH, CORNER_TOP, sourceRight, 0, CORNER_WIDTH, CORNER_TOP);
        piece(graphics, left, bottom, CORNER_WIDTH, CORNER_BOTTOM, 0, sourceBottom, CORNER_WIDTH, CORNER_BOTTOM);
        piece(graphics, right, bottom, CORNER_WIDTH, CORNER_BOTTOM, sourceRight, sourceBottom, CORNER_WIDTH, CORNER_BOTTOM);
        // Edges.
        piece(graphics, left + CORNER_WIDTH, top, middleWidth, CORNER_TOP, CORNER_WIDTH, 0, sourceMiddleWidth, CORNER_TOP);
        piece(graphics, left + CORNER_WIDTH, bottom, middleWidth, CORNER_BOTTOM, CORNER_WIDTH, sourceBottom, sourceMiddleWidth, CORNER_BOTTOM);
        piece(graphics, left, top + CORNER_TOP, CORNER_WIDTH, middleHeight, 0, CORNER_TOP, CORNER_WIDTH, sourceMiddleHeight);
        piece(graphics, right, top + CORNER_TOP, CORNER_WIDTH, middleHeight, sourceRight, CORNER_TOP, CORNER_WIDTH, sourceMiddleHeight);
    }

    private static void piece(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int u, int v,
                              int sourceWidth, int sourceHeight) {
        graphics.blit(GuiPipeline.TEXTURED, WINDOW, x, y, u, v, width, height, sourceWidth, sourceHeight,
                WINDOW_TEXTURE_SIZE, WINDOW_TEXTURE_SIZE);
    }
}
