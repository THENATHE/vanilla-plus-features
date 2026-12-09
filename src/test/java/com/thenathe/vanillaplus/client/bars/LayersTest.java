package com.thenathe.vanillaplus.client.bars;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LayersTest {
    @Test
    void twentyPointsFitTheFirstLayer() {
        assertEquals(new Layers(0, 20), Layers.of(20));
        assertEquals(new Layers(0, 1), Layers.of(1));
        assertFalse(Layers.needsLayers(20));
    }

    @Test
    void thePointAfterTwentyStartsTheSecondLayer() {
        assertEquals(new Layers(1, 1), Layers.of(21));
        assertEquals(new Layers(1, 20), Layers.of(40));
        assertEquals(new Layers(2, 1), Layers.of(41));
        assertTrue(Layers.needsLayers(21));
    }

    @Test
    void anEmptyBarHasNothingOnTop() {
        assertEquals(new Layers(0, 0), Layers.of(0));
        assertEquals(new Layers(0, 0), Layers.of(-3));
        assertFalse(Layers.of(0).hasLayerBelow());
    }

    @Test
    void onlyLaterLayersHaveOneBelow() {
        assertFalse(Layers.of(15).hasLayerBelow());
        assertTrue(Layers.of(35).hasLayerBelow());
    }
}
