package module04.p11_misconceptions;

import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.LongAdder;

/**
 * Misconception 10: "LongAdder is the fastest counter, so I use it for spend limits too."
 *
 * <p><b>Reality:</b> {@code LongAdder} spreads increments over several cells to avoid contention (تنافس الخيوط على المورد نفسه); {@code sum()}
 * adds the cells up without stopping writers, so it is not an atomic snapshot (لقطة متسقة للحالة في لحظة واحدة), and "sum, compare, add" is a
 * check-then-act. Two card payments of 600 against a 1,000 daily limit both see 0 and both pass: the customer
 * spends 1,200. Under load the overshoot grows with the number of concurrent authorizations.
 *
 * <p><b>Fix:</b> a limit needs a conditional atomic update: a CAS loop on {@link AtomicLong} that only adds if the
 * result stays within the limit (or a lock / a single-writer per card). Keep {@code LongAdder} for metrics
 * (requests served, bytes sent) where an approximate read is fine.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code compareAndSet(expected, new)}: updates only if the value is still {@code expected}; retry (إعادة المحاولة) in a loop (CAS).</li>
 *   <li>{@code incrementAndGet()} etc.: atomic {@code ++}/{@code --}/{@code +=} on Atomic* types.</li>
 *   <li>{@code LongAdder}: striped counter (تقسيم القفل/العداد إلى شرائح لتقليل التنافس), faster than AtomicLong under contention; {@code sum()} is not a snapshot.</li>
 * </ul>
 */
public final class M10AdderLimits {
    private M10AdderLimits() {
    }

    /** BAD: fast counter, broken limit. */
    public static final class BadDailyLimit {
        private final LongAdder spent = new LongAdder();
        private final long limitCents;

        public BadDailyLimit(long limitCents) {
            this.limitCents = limitCents;
        }

        public boolean authorize(long cents, Runnable betweenCheckAndAct) {
            if (spent.sum() + cents > limitCents) {    // check (not a snapshot, and not atomic with the add)
                return false;
            }
            betweenCheckAndAct.run();
            spent.add(cents);                          // act
            return true;
        }

        public long spent() {
            return spent.sum();
        }
    }

    /** GOOD: the check and the add are one CAS; a loser re-reads and re-checks. */
    public static final class GoodDailyLimit {
        private final AtomicLong spent = new AtomicLong();
        private final long limitCents;

        public GoodDailyLimit(long limitCents) {
            this.limitCents = limitCents;
        }

        public boolean authorize(long cents, Runnable beforeDecision) {
            beforeDecision.run();
            long current;
            do {
                current = spent.get();
                if (current + cents > limitCents) {
                    return false;
                }
            } while (!spent.compareAndSet(current, current + cents));
            return true;
        }

        /** Reversal (عكس القيد بقيد مقابل بدلاً من حذفه) / declined downstream (الخدمة التالية التي نستدعيها): give the amount back. */
        public void release(long cents) {
            spent.addAndGet(-cents);
        }

        public long spent() {
            return spent.get();
        }
    }
}
