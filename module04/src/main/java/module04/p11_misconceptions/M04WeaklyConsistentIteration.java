package module04.p11_misconceptions;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * Misconception 4: "Iterating a ConcurrentHashMap gives me a consistent picture, and per-key atomic updates keep
 * cross-key invariants (ثابت يجب أن يبقى صحيحاً دائماً)."
 *
 * <p><b>Reality:</b> CHM iterators, {@code values()}, {@code forEach} and the bulk {@code reduce*} methods are
 * <em>weakly consistent</em>: they never throw ConcurrentModificationException, but they may or may not reflect
 * updates that happen during the walk. A transfer is two per-key updates; if it lands between "read A" and
 * "read B", the total contains money that never existed (or misses money that did). An end-of-day (نهاية يوم العمل المصرفي حيث تُغلق الأرصدة وتُجرى التسويات) total, a
 * reconciliation (المطابقة: مقارنة سجلاتنا بكشف البنك) or a risk exposure (حجم التعرض للمخاطر) computed this way is wrong only under load, and never reproduces locally.
 *
 * <p><b>Fix:</b> make the invariant a single atomic unit. For small, read-heavy state: keep an immutable (غير قابل للتغيير بعد الإنشاء) map in
 * an {@link AtomicReference}; a transfer swaps in a new map with both legs applied, and a reader sees exactly one
 * version. For large or write-heavy state: a lock over the group of keys, or a ledger (دفتر الأستاذ: السجل المحاسبي للقيود) with versioned snapshots (لقطة متسقة للحالة في لحظة واحدة)
 * ({@code p10_ledger}).
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code merge(k, v, fn)}: insert if absent, otherwise combine with the old value; ideal for counting and summing.</li>
 *   <li>{@code List.copyOf}/{@code Set.copyOf}/{@code Map.copyOf}: immutable copies; reject {@code null}s.</li>
 *   <li>{@code ConcurrentHashMap}: thread-safe (آمن عند الاستخدام من عدة خيوط معاً) map; use {@code compute}/{@code merge}/{@code putIfAbsent} for atomic updates, never get-then-put.</li>
 *   <li>{@code updateAndGet(fn)}: atomic update with a function; it may run more than once, so keep it side-effect (أثر جانبي: تغيير حالة خارج الدالة) free.</li>
 * </ul>
 */
public final class M04WeaklyConsistentIteration {
    private M04WeaklyConsistentIteration() {
    }

    /** BAD: each leg is atomic, the pair is not; the total walks a moving target. */
    public static final class BadBalanceSheet {
        private final Map<String, Long> balances = new ConcurrentHashMap<>();

        public BadBalanceSheet(Map<String, Long> opening) {
            balances.putAll(opening);
        }

        public void transfer(String from, String to, long cents) {
            balances.merge(from, -cents, Long::sum);   // leg 1
            balances.merge(to, cents, Long::sum);      // leg 2: a reader can run between the legs
        }

        /** @param afterEachEntry called with the key just read (lets tests interleave a transfer) */
        public long total(Consumer<String> afterEachEntry) {
            long sum = 0;
            for (Map.Entry<String, Long> e : balances.entrySet()) {
                sum += e.getValue();
                afterEachEntry.accept(e.getKey());
            }
            return sum;
        }
    }

    /** GOOD: one immutable version per state change; a reader always sees one whole version. */
    public static final class GoodBalanceSheet {
        private final AtomicReference<Map<String, Long>> state;

        public GoodBalanceSheet(Map<String, Long> opening) {
            state = new AtomicReference<>(Map.copyOf(opening));
        }

        public void transfer(String from, String to, long cents) {
            state.updateAndGet(current -> {            // may retry (إعادة المحاولة) under contention (تنافس الخيوط على المورد نفسه): keep it pure
                Map<String, Long> next = new HashMap<>(current);
                next.merge(from, -cents, Long::sum);
                next.merge(to, cents, Long::sum);
                return Map.copyOf(next);               // O(n) copy per write: fine for small, read-heavy maps
            });
        }

        public long total(Consumer<String> afterEachEntry) {
            Map<String, Long> snapshot = state.get(); // one version for the whole walk
            long sum = 0;
            for (Map.Entry<String, Long> e : snapshot.entrySet()) {
                sum += e.getValue();
                afterEachEntry.accept(e.getKey());
            }
            return sum;
        }
    }
}
