package module04.p07_cache;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Read-through FX rate (سعر صرف العملة) cache ("memoizer (حفظ نتيجة الحساب لإعادة استخدامها)") on ConcurrentHashMap.
 *
 * <p>Problems it solves, and how:
 * <ul>
 *   <li><b>Cache stampede (تدافع: طلبات كثيرة تعيد حساب القيمة نفسها معاً)</b>: 500 concurrent quote requests for EUR/USD on a cold cache must trigger ONE call to the
 *   rate provider. The map stores {@code CompletableFuture}s; {@code compute} installs a future atomically, and
 *   every other caller joins the same future.</li>
 *   <li><b>Slow loader inside a map lock</b>: the provider call runs OUTSIDE {@code compute} (we only create the
 *   future inside it), so other keys in the same bin are not blocked by network latency (زمن الاستجابة).</li>
 *   <li><b>Caching failures</b>: a failed load is removed (only if it is still the same future) so the next caller
 *   retries (إعادة المحاولة) instead of seeing a cached exception for the whole TTL (مدة الصلاحية قبل الحذف التلقائي).</li>
 *   <li><b>Staleness</b>: each entry has a TTL; {@link #invalidate} supports push-based invalidation when the
 *   treasury desk publishes new rates.</li>
 * </ul>
 * FX quotes (عرض سعر صالح لفترة محددة) shown to a customer must also carry their own expiry (quote id + valid-until) so the executed rate
 * matches the quoted one even if the cache refreshes in between.
 *
 * <p><b>Thread safety:</b> YES. When many threads ask for a rate that isn't cached yet, only the first one loads
 * it; the others wait for that same result. So 30 requests make one call to the rate provider. The slow loading
 * happens outside the map's lock, so other currency pairs aren't blocked. A failed load is not saved, so the next
 * request tries again.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code instanceof Type t} (Java 16): tests and casts in one step; {@code t} is only in scope where the test is true.</li>
 *   <li>{@code compute(k, (key, old) -> new)}: read-modify-write of one entry (atomic on ConcurrentHashMap); {@code null} removes.</li>
 *   <li>{@code ConcurrentHashMap}: thread-safe (آمن عند الاستخدام من عدة خيوط معاً) map; use {@code compute}/{@code merge}/{@code putIfAbsent} for atomic updates, never get-then-put.</li>
 *   <li>{@code completedFuture}/{@code failedFuture}: futures that are already done, handy for fallbacks (بديل احتياطي عند الفشل) and tests.</li>
 *   <li>Async failures arrive wrapped in {@code CompletionException}/{@code ExecutionException}; use {@code getCause()}.</li>
 *   <li>{@code join()}: like {@code get()} but throws the unchecked {@code CompletionException}.</li>
 *   <li>{@code getCause()}: the original exception; always pass it on when wrapping ({@code new X(msg, cause)}).</li>
 * </ul>
 */
public final class FxRateCache {
    private record Timed(CompletableFuture<BigDecimal> rate, Instant loadedAt) {
    }

    private final ConcurrentHashMap<String, Timed> cache = new ConcurrentHashMap<>();
    private final Function<String, BigDecimal> provider;
    private final Duration ttl;
    private final Supplier<Instant> clock;

    public FxRateCache(Function<String, BigDecimal> provider, Duration ttl, Supplier<Instant> clock) {
        this.provider = Objects.requireNonNull(provider, "provider");
        this.ttl = Objects.requireNonNull(ttl, "ttl");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public BigDecimal rate(String pair) {
        Instant now = clock.get();
        CompletableFuture<BigDecimal> rateFunctionCF = new CompletableFuture<>();

        Timed timedEntry = cache.compute(pair, (k, existing) -> {
            boolean condition = existing != null &&
                    now.isBefore(existing.loadedAt().plus(ttl)) &&
                    !existing.rate().isCompletedExceptionally();
            return condition ? existing : new Timed(rateFunctionCF, now);
        });

        if (timedEntry.rate() == rateFunctionCF) { // we won: load outside the map's bin lock
            try {
                rateFunctionCF.complete(provider.apply(pair));
            } catch (RuntimeException e) {
                rateFunctionCF.completeExceptionally(e);
                cache.remove(pair, timedEntry); // don't cache failures; only remove OUR timedEntry
            }
        }

        try {
            return timedEntry.rate().join();
        } catch (CompletionException e) {
            throw e.getCause() instanceof RuntimeException re ? re : e;
        }
    }

    public void invalidate(String pair) {
        cache.remove(pair);
    }

    public int size() {
        return cache.size();
    }
}
