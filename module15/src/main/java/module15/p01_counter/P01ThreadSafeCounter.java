package module15.p01_counter;

import java.util.concurrent.atomic.AtomicLong;

/**
 * P01 - Thread-safe (آمن عند الاستخدام من عدة خيوط معاً) counter with increment, decrement-not-below-zero and snapshot (لقطة متسقة للحالة في لحظة واحدة).
 * Interview angle: explain why `count++` fails, offer synchronized vs CAS, discuss LongAdder for write-heavy use.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code compareAndSet(expected, new)}: updates only if the value is still {@code expected}; retry (إعادة المحاولة) in a loop (CAS).</li>
 *   <li>{@code incrementAndGet()} etc.: atomic {@code ++}/{@code --}/{@code +=} on Atomic* types.</li>
 * </ul>
 */
public final class P01ThreadSafeCounter {
    private final AtomicLong value = new AtomicLong();

    public long increment() {
        return value.incrementAndGet();
    }

    /** Never goes below zero: CAS loop with a precondition (شرط مسبق يجب تحققه قبل التنفيذ). Returns false when it would. */
    public boolean decrement() {
        while (true) {
            long cur = value.get();
            if (cur == 0) return false;
            if (value.compareAndSet(cur, cur - 1)) return true;
        }
    }

    public long get() {
        return value.get();
    }

    /** Reset returning the previous value (e.g. flush metrics every minute). */
    public long getAndReset() {
        return value.getAndSet(0);
    }
}
