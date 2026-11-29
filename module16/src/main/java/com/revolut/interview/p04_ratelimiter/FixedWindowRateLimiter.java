package com.revolut.interview.p04_ratelimiter;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.LongSupplier;

/**
 * Kata 4a: fixed window (نافذة زمنية ثابتة تبدأ من جديد كل فترة). Simple, O(1), but allows up to 2x the limit across a window boundary.
 * Window counters are keyed by (key, windowIndex) so old windows are naturally abandoned; purge() removes them.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code Math.floorDiv}/{@code floorMod}: round towards negative infinity; {@code floorMod} is never negative for a positive divisor.</li>
 *   <li>{@code computeIfAbsent(k, f)}: creates and stores a value only if the key is missing (cache / multimap idiom).</li>
 *   <li>{@code removeIf(predicate)}: removes all matches safely in one pass (no ConcurrentModificationException).</li>
 *   <li>{@code ConcurrentHashMap}: thread-safe (آمن عند الاستخدام من عدة خيوط معاً) map; use {@code compute}/{@code merge}/{@code putIfAbsent} for atomic updates, never get-then-put.</li>
 *   <li>{@code incrementAndGet()} etc.: atomic {@code ++}/{@code --}/{@code +=} on Atomic* types.</li>
 * </ul>
 */
public final class FixedWindowRateLimiter implements RateLimiter {
    private record WindowKey(String key, long window) {
    }

    private final int limit;
    private final long windowMillis;
    private final LongSupplier millisClock;
    private final ConcurrentHashMap<WindowKey, AtomicInteger> counters = new ConcurrentHashMap<>();

    public FixedWindowRateLimiter(int limit, long windowMillis, LongSupplier millisClock) {
        if (limit <= 0 || windowMillis <= 0) throw new IllegalArgumentException("limit and window must be positive");
        this.limit = limit;
        this.windowMillis = windowMillis;
        this.millisClock = millisClock;
    }

    @Override
    public boolean allow(String key) {
        long window = Math.floorDiv(millisClock.getAsLong(), windowMillis);
        AtomicInteger c = counters.computeIfAbsent(new WindowKey(key, window), k -> new AtomicInteger());
        if (c.incrementAndGet() <= limit) return true;
        c.decrementAndGet(); // keep the counter honest for metrics
        return false;
    }

    public int purge() {
        long current = Math.floorDiv(millisClock.getAsLong(), windowMillis);
        int before = counters.size();
        counters.keySet().removeIf(k -> k.window() < current);
        return before - counters.size();
    }
}
