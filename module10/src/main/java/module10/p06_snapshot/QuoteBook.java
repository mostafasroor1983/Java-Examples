package module10.p06_snapshot;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

/**
 * GOOD: publish an IMMUTABLE (غير قابل للتغيير بعد الإنشاء) snapshot (لقطة متسقة للحالة في لحظة واحدة) through one AtomicReference (a volatile under the hood).
 *
 * <p>JMM reasoning: the writer builds a fully constructed {@link Snapshot} (final fields, unmodifiable map), then does
 * one volatile write of the reference. Any reader that sees the new reference also sees everything written before
 * that write (volatile write happens-before (علاقة يحدث-قبل: تضمن أن يرى خيطٌ ما كتبه خيطٌ آخر) subsequent volatile read), so bid, ask, version and timestamp are always
 * mutually consistent. Readers never lock; writers use copy-on-write (النسخ عند الكتابة).
 *
 * <p>Fits read-heavy data that changes in batches: FX quote (عرض سعر صالح لفترة محددة) books, fee schedules, fraud (الاحتيال) rule sets, feature flags (مفتاح لتفعيل ميزة أو إيقافها دون نشر جديد).
 * Does not fit large maps with high write rates, since each update copies the whole map.
 *
 * <p><b>Thread safety:</b> YES. Quotes are never changed in place. {@code publish} builds a brand-new, read-only
 * snapshot and swaps it in with one atomic step; if another writer swapped first, it tries again, so no update is
 * lost. A reader takes one snapshot and gets a matching set of prices from the same moment. Watch out: the update
 * code may run twice, so it must not have side effects.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code List.copyOf}/{@code Set.copyOf}/{@code Map.copyOf}: immutable copies; reject {@code null}s.</li>
 *   <li>{@code List.of}/{@code Set.of}/{@code Map.of}: immutable; no {@code null}s; {@code Set.of}/{@code Map.of} reject duplicates and have no fixed order.</li>
 *   <li>{@code Optional.ofNullable(x)}: empty if {@code x} is {@code null}.</li>
 *   <li>{@code updateAndGet(fn)}: atomic update with a function; it may run more than once, so keep it side-effect (أثر جانبي: تغيير حالة خارج الدالة) free.</li>
 * </ul>
 */
public final class QuoteBook {
    public record Quote(long bidMicros, long askMicros) {
        public Quote {
            if (bidMicros <= 0 || askMicros < bidMicros) throw new IllegalArgumentException("crossed or invalid quote");
        }
    }

    /** Immutable: final fields + Map.copyOf. Safe to share without synchronisation once published. */
    public record Snapshot(long version, Instant asOf, Map<String, Quote> quotes) {
        public Snapshot {
            quotes = Map.copyOf(quotes);
        }
    }

    private final AtomicReference<Snapshot> current =
            new AtomicReference<>(new Snapshot(0, Instant.EPOCH, Map.of()));

    /** Atomically applies a batch of quote updates (copy-on-write). Retries (إعادة المحاولة) internally on concurrent writers. */
    public Snapshot publish(Map<String, Quote> updates, Instant asOf) {
        Objects.requireNonNull(updates, "updates");
        return current.updateAndGet(prev -> {
            // must be side-effect free: updateAndGet may call this more than once under contention (تنافس الخيوط على المورد نفسه)
            Map<String, Quote> next = new HashMap<>(prev.quotes());
            next.putAll(updates);
            return new Snapshot(prev.version() + 1, asOf, next);
        });
    }

    /** One volatile read: everything a caller needs for pricing comes from the same consistent snapshot. */
    public Snapshot snapshot() {
        return current.get();
    }

    public Optional<Quote> quote(String pair) {
        return Optional.ofNullable(current.get().quotes().get(pair));
    }
}
