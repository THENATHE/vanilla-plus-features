package com.thenathe.vanillaplus.portable;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.LongSupplier;

/** Allows at most {@code limit} requests per player in any one-second window. */
public final class RateLimiter {
    private static final long WINDOW_MILLIS = 1000;

    private final int limit;
    private final LongSupplier clock;
    private final Map<UUID, Deque<Long>> recent = new HashMap<>();

    public RateLimiter(int limit, LongSupplier clock) {
        this.limit = limit;
        this.clock = clock;
    }

    /** Records a request and says whether it is within the limit. Refused requests are not counted. */
    public boolean tryAcquire(UUID player) {
        long now = clock.getAsLong();
        Deque<Long> times = recent.computeIfAbsent(player, ignored -> new ArrayDeque<>());
        while (!times.isEmpty() && now - times.peekFirst() >= WINDOW_MILLIS) {
            times.pollFirst();
        }
        if (times.size() >= limit) {
            return false;
        }
        times.addLast(now);
        return true;
    }

    public void forget(UUID player) {
        recent.remove(player);
    }
}
