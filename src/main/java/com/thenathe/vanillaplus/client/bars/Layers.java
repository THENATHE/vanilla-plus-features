package com.thenathe.vanillaplus.client.bars;

/**
 * How a bar value folds into one row of ten icons. Each layer holds twenty points (ten icons of two halves); the
 * top layer is the one the value ends in, drawn over a full row of the layer below.
 *
 * @param layer  the top layer, counting from 0
 * @param onTop  the points shown in the top layer, 1 to 20 (0 only for an empty bar)
 */
public record Layers(int layer, int onTop) {
    public static final int POINTS_PER_LAYER = 20;

    public static Layers of(int points) {
        if (points <= 0) {
            return new Layers(0, 0);
        }
        int layer = (points - 1) / POINTS_PER_LAYER;
        return new Layers(layer, points - layer * POINTS_PER_LAYER);
    }

    /** Whether a value this large needs more than one layer at all. */
    public static boolean needsLayers(int points) {
        return points > POINTS_PER_LAYER;
    }

    public boolean hasLayerBelow() {
        return layer > 0;
    }
}
