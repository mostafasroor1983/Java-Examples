package module04.p06_idempotency;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Idempotency keys (مفتاح عدم التكرار: يضمن تنفيذ الطلب مرة واحدة) for payment APIs: the first caller with a key executes the operation,
 * concurrent callers with the same key get the same result (or wait for it), later callers get the cached response.
 * <p>
 * computeIfAbsent runs the supplier at most once per key - this is the atomic "claim" step.
 * Entries carry a TTL (مدة الصلاحية قبل الحذف التلقائي) and are evicted lazily (تُحذف بشكل كسول / تُزال عند الحاجة)
 * on access and eagerly (فوري: يُحسب مباشرة لا عند الحاجة) via purgeExpired() (حذف المفاتيح منتهية الصلاحية).
 *
 * <p><b>Thread safety:</b> YES. The check ("is this key already done?") and the save happen in one {@code compute}
 * call, and the map lets only one thread at a time do that for a key. So if 10 threads send the same key, the
 * payment runs once and all 10 get the same answer. Watch out: other callers of that key wait while it runs, and
 * it only protects one server.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code isBlank()} / {@code strip()} (Java 11): empty-or-whitespace check / Unicode-aware {@code trim()}.</li>
 *   <li>{@code compute(k, (key, old) -> new)}: read-modify-write of one entry (atomic on ConcurrentHashMap); {@code null} removes.</li>
 *   <li>{@code removeIf(predicate)}: removes all matches safely in one pass (no ConcurrentModificationException).</li>
 *   <li>{@code ConcurrentHashMap}: thread-safe (آمن عند الاستخدام من عدة خيوط معاً) map; use {@code compute}/{@code merge}/{@code putIfAbsent} for atomic updates, never get-then-put.</li>
 * </ul>
 */
public final class IdempotencyCache<R> {
    private record Entry<R>(R response, Instant expiresAt) { }

    private final ConcurrentHashMap<String, Entry<R>> cache = new ConcurrentHashMap<>();
    private final Duration ttl;
    private final Supplier<Instant> clock;

    public IdempotencyCache(Duration ttl, Supplier<Instant> clock) {
        if (ttl.isNegative() || ttl.isZero()) throw new IllegalArgumentException("ttl must be positive");
        this.ttl = ttl;
        this.clock = Objects.requireNonNull(clock);
    }

    /**
     * Executes `operation` at most once per key within the TTL window.
     * Note: the supplier must not touch this cache (CHM forbids recursive updates).
     */
    public R execute(String idempotencyKey, Supplier<R> operation) {
        validateKey(idempotencyKey);
        Instant now = clock.get();
        Entry<R> entry = cache.compute(idempotencyKey, (k, existing) -> {
            if (existing != null && existing.expiresAt().isAfter(now)) {
                return existing;
            }
            // in case the key already exists => operation will not be executed.
            return new Entry<>(operation.get(), now.plus(ttl));
        });
        return entry.response();
    }

    public Optional<R> peek(String idempotencyKey) {
        Entry<R> e = cache.get(idempotencyKey);
        if (e == null) return Optional.empty();
        if (!e.expiresAt().isAfter(clock.get())) {
            cache.remove(idempotencyKey, e);
            return Optional.empty();
        }
        return Optional.of(e.response());
    }

    public int purgeExpired() {
        Instant now = clock.get();
        int before = cache.size();
        cache.entrySet()
                .removeIf(en -> !en.getValue().expiresAt().isAfter(now));
        return before - cache.size();
    }

    //weakly consistent snapshot
    public int size() {
        return cache.size();
    }

    private static void validateKey(String key) {
        if (key == null || key.isBlank() || key.length() > 128) {
            throw new IllegalArgumentException("idempotency key must be 1..128 non-blank chars");
        }
    }
}
