package com.thenathe.vanillaplus.client.bars;

import com.thenathe.vanillaplus.client.settings.Setting;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;

/**
 * The colours a second layer of hearts or armour can take. They come from a palette chosen to stay apart for
 * people with red-green colour blindness, so a blue layer never reads as the red one below it.
 */
public final class LayerColours {
    public static final int BLUE = 0x56B4E9;
    public static final int PURPLE = 0xCC79A7;
    public static final int GREEN = 0x009E73;
    public static final int ORANGE = 0xE69F00;
    public static final int WHITE = 0xF0F0F0;
    public static final int DEFAULT = BLUE;
    /** Layers below the top one, other than the red first layer, are drawn this much darker. */
    private static final float LOWER_LAYER_SHADE = 0.6F;

    private LayerColours() {
    }

    public static List<Setting.Swatch> swatches() {
        return List.of(
                swatch(BLUE, "blue"),
                swatch(PURPLE, "purple"),
                swatch(GREEN, "green"),
                swatch(ORANGE, "orange"),
                swatch(WHITE, "white"));
    }

    /** The tint for a layer drawn on top. */
    public static int top(int rgb) {
        return ARGB.opaque(rgb);
    }

    /** The tint for a layer drawn underneath the top one. */
    public static int below(int rgb) {
        return ARGB.scaleRGB(ARGB.opaque(rgb), LOWER_LAYER_SHADE);
    }

    private static Setting.Swatch swatch(int rgb, String name) {
        return new Setting.Swatch(rgb, Component.translatable("vanilla_plus_features.colour." + name));
    }
}
