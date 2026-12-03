package module10.p05_cas;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Hand-written CAS loop: read, compute, compareAndSet, retry (إعادة المحاولة). This is what incrementAndGet does internally.
 *
 * <p><b>Thread safety:</b> YES, without locks. Each update reads the value, works out the new one, then saves it
 * with {@code compareAndSet}: "save only if the value is still what I read". If another thread changed it first,
 * the save fails and the loop tries again. {@code addIfUnder} checks the cap in the same step, so the total can
 * never go over it.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code compareAndSet(expected, new)}: updates only if the value is still {@code expected}; retry in a loop (CAS).</li>
 *   <li>{@code incrementAndGet()} etc.: atomic {@code ++}/{@code --}/{@code +=} on Atomic* types.</li>
 * </ul>
 */
public final class CasCounter {
    private final AtomicLong value = new AtomicLong();
    private final AtomicLong casFailures = new AtomicLong();

    public long increment() {
        while (true) {
            long current = value.get();
            long next = current + 1;
            if (value.compareAndSet(current, next)) {
                return next;
            }
            casFailures.incrementAndGet(); // contention (تنافس الخيوط على المورد نفسه): someone else won, retry
        }
    }

    /** Conditional update: only add if it keeps the value under a cap (a credit limit (حد الائتمان الأقصى المسموح)). */
    public boolean addIfUnder(long delta, long cap) {
        while (true) {
            long current = value.get();
            long next = current + delta;
            if (next > cap) return false;
            if (value.compareAndSet(current, next)) return true;
        }
    }

    public long get() {
        return value.get();
    }

    public long casFailures() {
        return casFailures.get();
    }
}
