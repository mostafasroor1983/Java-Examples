package module04.p08_ratelimiter;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Sliding-window (نافذة منزلقة تتحرك مع الزمن) log rate limiter (تحديد المعدل: حد لعدد الطلبات في فترة): at most `limit` requests per `window` per key.
 * Each key holds a deque of timestamps; on each request we evict timestamps older than now - window.
 * Memory: O(limit) per key. Exact (no boundary burst like fixed windows).
 *
 * Per-key synchronisation on the deque keeps different keys independent.
 *
 * <p><b>Thread safety:</b> MOSTLY. Each key has its own list of request times, and {@code synchronized (log)} lets
 * only one thread at a time clean, check and add to that list, so the limit holds. One small gap: {@code
 * purgeIdleKeys()} can delete a list just as a request is being added to it, so that one request is not counted.
 * Fix: do all the work inside one {@code logs.compute(key, ...)} call.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code computeIfAbsent(k, f)}: creates and stores a value only if the key is missing (cache / multimap idiom).</li>
 *   <li>{@code removeIf(predicate)}: removes all matches safely in one pass (no ConcurrentModificationException).</li>
 *   <li>{@code ArrayDeque}: the default stack ({@code push}/{@code pop}) and queue ({@code offer}/{@code poll}); no {@code null}s.</li>
 *   <li>{@code ConcurrentHashMap}: thread-safe (آمن عند الاستخدام من عدة خيوط معاً) map; use {@code compute}/{@code merge}/{@code putIfAbsent} for atomic updates, never get-then-put.</li>
 * </ul>
 */
public final class SlidingWindowRateLimiter {
    private final int limit;
    private final Duration window;
    private final Supplier<Instant> clock;
    private final ConcurrentHashMap<String, Deque<Instant>> logs = new ConcurrentHashMap<>();

    public SlidingWindowRateLimiter(int limit, Duration window, Supplier<Instant> clock) {
        if (limit <= 0) throw new IllegalArgumentException("limit must be positive");
        if (window.isZero() || window.isNegative()) throw new IllegalArgumentException("window must be positive");
        this.limit = limit;
        this.window = window;
        this.clock = Objects.requireNonNull(clock);
    }

    public boolean tryAcquire(String key) {
        Objects.requireNonNull(key, "key");
        Instant now = clock.get();
        Deque<Instant> log = logs.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (log) {
            Instant cutoff = now.minus(window);
            while (!log.isEmpty() && !log.peekFirst().isAfter(cutoff)) {
                log.pollFirst();
            }
            if (log.size() >= limit) {
                return false;
            }
            log.addLast(now);
            return true;
        }
    }

    public int currentCount(String key) {
        Deque<Instant> log = logs.get(key);
        if (log == null) return 0;
        synchronized (log) {
            Instant cutoff = clock.get().minus(window);
            return (int) log.stream().filter(t -> t.isAfter(cutoff)).count();
        }
    }

    /** Housekeeping: drop keys with no recent activity so the map does not grow forever. */
    public int purgeIdleKeys() {
        Instant cutoff = clock.get().minus(window);
        int before = logs.size();
        logs.entrySet().removeIf(e -> {
            Deque<Instant> log = e.getValue();
            synchronized (log) {
                return log.isEmpty() || !log.peekLast().isAfter(cutoff);
            }
        });
        return before - logs.size();
    }
}
