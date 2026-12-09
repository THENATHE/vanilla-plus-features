package com.thenathe.vanillaplus.portable;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class RateLimiterTest {
    final AtomicLong now = new AtomicLong(10_000);
    final RateLimiter limiter = new RateLimiter(5, now::get);
    final UUID player = UUID.randomUUID();

    @Test
    void allowsFivePerSecondAndRefusesTheSixth() {
        for (int request = 0; request < 5; request++) {
            assertTrue(limiter.tryAcquire(player));
        }
        assertFalse(limiter.tryAcquire(player));
    }

    @Test
    void theWindowSlides() {
        for (int request = 0; request < 5; request++) {
            assertTrue(limiter.tryAcquire(player));
            now.addAndGet(100);
        }
        assertFalse(limiter.tryAcquire(player), "five in the last 500 ms");
        now.addAndGet(600);
        assertTrue(limiter.tryAcquire(player), "the first one is over a second old now");
    }

    @Test
    void refusedRequestsDontCount() {
        for (int request = 0; request < 5; request++) {
            limiter.tryAcquire(player);
        }
        for (int spam = 0; spam < 50; spam++) {
            limiter.tryAcquire(player);
        }
        now.addAndGet(1000);
        assertTrue(limiter.tryAcquire(player));
    }

    @Test
    void playersAreCountedSeparately() {
        for (int request = 0; request < 5; request++) {
            limiter.tryAcquire(player);
        }
        assertTrue(limiter.tryAcquire(UUID.randomUUID()));
    }
}
