package com.yutong.flag.logic;

import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RequestRateLimiterTest {
    private static final UUID ALICE = new UUID(1L, 1L);
    private static final UUID BOB = new UUID(2L, 2L);

    @Test
    void limitsPerPlayerAndDoesNotChargeRejectedRequests() {
        AtomicLong clock = new AtomicLong(100L);
        RequestRateLimiter limiter = new RequestRateLimiter(clock::get);
        assertTrue(limiter.tryAcquire(ALICE, 2));
        assertTrue(limiter.tryAcquire(ALICE, 2));
        assertFalse(limiter.tryAcquire(ALICE, 2));
        assertFalse(limiter.tryAcquire(ALICE, 2));
        assertEquals(2, limiter.acceptedCount(ALICE));
        assertTrue(limiter.tryAcquire(BOB, 2), "other players have independent windows");
        assertTrue(limiter.tryAcquire(BOB, 2));
        assertFalse(limiter.tryAcquire(BOB, 2));
        assertEquals(2, limiter.acceptedCount(BOB));
    }

    @Test
    void windowIsSlidingAndExpiresAtExactlyOneSecond() {
        AtomicLong clock = new AtomicLong(0L);
        RequestRateLimiter limiter = new RequestRateLimiter(clock::get);
        assertTrue(limiter.tryAcquire(ALICE, 2));
        clock.set(RequestRateLimiter.WINDOW_NANOS / 2);
        assertTrue(limiter.tryAcquire(ALICE, 2));
        clock.set(RequestRateLimiter.WINDOW_NANOS - 1);
        assertFalse(limiter.tryAcquire(ALICE, 2));
        clock.set(RequestRateLimiter.WINDOW_NANOS);
        assertTrue(limiter.tryAcquire(ALICE, 2), "oldest request leaves the window");
        assertFalse(limiter.tryAcquire(ALICE, 2), "second request is still inside");
        clock.set(RequestRateLimiter.WINDOW_NANOS * 3 / 2);
        assertTrue(limiter.tryAcquire(ALICE, 2));
        assertEquals(2, limiter.acceptedCount(ALICE));
    }

    @Test
    void clearAndInvalidArgumentsAreHandled() {
        RequestRateLimiter limiter = new RequestRateLimiter(() -> 0L);
        assertFalse(limiter.tryAcquire(null, 5));
        assertFalse(limiter.tryAcquire(ALICE, 0));
        assertFalse(limiter.tryAcquire(ALICE, -1));
        assertEquals(0, limiter.acceptedCount(ALICE));
        assertTrue(limiter.tryAcquire(ALICE, 1));
        assertFalse(limiter.tryAcquire(ALICE, 1));
        limiter.clear(ALICE);
        assertTrue(limiter.tryAcquire(ALICE, 1));
        limiter.clearAll();
        assertEquals(0, limiter.acceptedCount(ALICE));
    }
}
