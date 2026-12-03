package module10.p09_misconceptions;

import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Misconception 3: "Two atomic variables updated one after the other stay consistent."
 *
 * <p><b>Why it fails:</b> each variable is atomic on its own, but a reader can run between the two updates and
 * see the money debited from A but not yet credited to B: the total is wrong for that moment. A report,
 * a risk check or a reconciliation (المطابقة: مقارنة سجلاتنا بكشف البنك) that runs then reports a "missing" 100.
 *
 * <p><b>Fix:</b> put all related values in ONE immutable (غير قابل للتغيير بعد الإنشاء) object and swap it with a single CAS
 * ({@code AtomicReference<Balances>}). Readers always see a whole before-state or a whole after-state.
 *
 * <p><b>Takeaway:</b> an invariant (ثابت يجب أن يبقى صحيحاً دائماً) across several fields needs one atomic step, not several.
 */
public final class M03TwoAtomicsAreNotOne {
    private M03TwoAtomicsAreNotOne() {
    }

    /** BAD: two independent atomics. */
    public static final class BadBook {
        private final AtomicLong a = new AtomicLong(1_000);
        private final AtomicLong b = new AtomicLong(1_000);

        public void transfer(long amount, Runnable betweenWrites) {
            a.addAndGet(-amount);
            betweenWrites.run();            // a reader here sees a broken total
            b.addAndGet(amount);
        }

        public long total() {
            return a.get() + b.get();
        }
    }

    /** One consistent state. */
    public record Balances(long a, long b) {
        long total() {
            return a + b;
        }
    }

    /** GOOD: one immutable snapshot (لقطة متسقة للحالة في لحظة واحدة) swapped atomically. */
    public static final class GoodBook {
        private final AtomicReference<Balances> state = new AtomicReference<>(new Balances(1_000, 1_000));

        public void transfer(long amount, Runnable beforeSwap) {
            beforeSwap.run();               // a reader here sees the full old state
            state.updateAndGet(s -> new Balances(s.a() - amount, s.b() + amount));
        }

        public long total() {
            return state.get().total();
        }
    }
}
