package com.yutong.flag.logic;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.LongSupplier;

/**
 * Per-player sliding-window limiter. Server-thread confined; rejected requests
 * are never recorded in the window.
 */
public final class RequestRateLimiter {
    public static final long WINDOW_NANOS = 1_000_000_000L;

    private final LongSupplier clockNanos;
    private final Map<UUID, Deque<Long>> accepted = new HashMap<>();

    public RequestRateLimiter(LongSupplier clockNanos) {
        this.clockNanos = clockNanos;
    }

    public boolean tryAcquire(UUID playerId, int limitPerSecond) {
        if (playerId == null || limitPerSecond <= 0) {
            return false;
        }
        long now = clockNanos.getAsLong();
        Deque<Long> window = accepted.computeIfAbsent(playerId, ignored -> new ArrayDeque<>());
        while (!window.isEmpty() && now - window.peekFirst() >= WINDOW_NANOS) {
            window.pollFirst();
        }
        if (window.size() >= limitPerSecond) {
            return false;
        }
        window.addLast(now);
        return true;
    }

    public void clear(UUID playerId) {
        accepted.remove(playerId);
    }

    public void clearAll() {
        accepted.clear();
    }

    int acceptedCount(UUID playerId) {
        Deque<Long> window = accepted.get(playerId);
        return window == null ? 0 : window.size();
    }
}
