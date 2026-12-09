package com.thenathe.vanillaplus.catchup;

import java.util.random.RandomGenerator;
import net.minecraft.util.RandomSource;

/** The game's random source, seen as a Java one so the catch-up models can be tested without the game. */
public record SourceRandom(RandomSource source) implements RandomGenerator {
    @Override
    public long nextLong() {
        return source.nextLong();
    }

    @Override
    public double nextDouble() {
        return source.nextDouble();
    }

    @Override
    public int nextInt(int bound) {
        return source.nextInt(bound);
    }
}
