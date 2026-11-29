package module15.p06_dedup;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * P06 - Deduplicate events (e.g. webhook redeliveries) by id within a TTL (مدة الصلاحية قبل الحذف التلقائي) window, bounded memory via purge.
 * `firstSeen` is atomic: exactly one caller gets true for a given id within the window.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code compute(k, (key, old) -> new)}: read-modify-write of one entry (atomic on ConcurrentHashMap); {@code null} removes.</li>
 *   <li>{@code removeIf(predicate)}: removes all matches safely in one pass (no ConcurrentModificationException).</li>
 *   <li>{@code ConcurrentHashMap}: thread-safe (آمن عند الاستخدام من عدة خيوط معاً) map; use {@code compute}/{@code merge}/{@code putIfAbsent} for atomic updates, never get-then-put.</li>
 * </ul>
 */
public final class P06EventDeduplicator {
    private final ConcurrentHashMap<String, Instant> seen = new ConcurrentHashMap<>();
    private final Duration window;
    private final Supplier<Instant> clock;

    public P06EventDeduplicator(Duration window, Supplier<Instant> clock) {
        if (window.isZero() || window.isNegative()) throw new IllegalArgumentException("window must be positive");
        this.window = window;
        this.clock = Objects.requireNonNull(clock);
    }

    public boolean firstSeen(String eventId) {
        Objects.requireNonNull(eventId);
        Instant now = clock.get();
        Instant cutoff = now.minus(window);
        boolean[] fresh = {false};
        seen.compute(eventId, (k, prev) -> {
            if (prev == null || !prev.isAfter(cutoff)) {
                fresh[0] = true;
                return now;
            }
            return prev;
        });
        return fresh[0];
    }

    public int purgeExpired() {
        Instant cutoff = clock.get().minus(window);
        int before = seen.size();
        seen.entrySet().removeIf(e -> !e.getValue().isAfter(cutoff));
        return before - seen.size();
    }

    public int size() {
        return seen.size();
    }
}
