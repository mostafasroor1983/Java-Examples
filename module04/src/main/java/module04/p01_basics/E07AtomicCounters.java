package module04.p01_basics;

import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.LongAdder;

/**
 * Simple example 7: thread-safe (آمن عند الاستخدام من عدة خيوط معاً) counters.
 *
 * <ul>
 *   <li>{@link AtomicLong}: when each caller needs the exact new value, e.g. unique, increasing ids.</li>
 *   <li>{@link LongAdder}: when many threads only add and someone reads the total now and then, e.g. a
 *   "payments processed" metric. Faster under heavy contention (تنافس الخيوط على المورد نفسه), but {@code sum()} is not a snapshot (لقطة متسقة للحالة في لحظة واحدة), so never use
 *   it to enforce a limit.</li>
 * </ul>
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code incrementAndGet()} etc.: atomic {@code ++}/{@code --}/{@code +=} on Atomic* types.</li>
 *   <li>{@code LongAdder}: striped counter (تقسيم القفل/العداد إلى شرائح لتقليل التنافس), faster than AtomicLong under contention; {@code sum()} is not a snapshot.</li>
 * </ul>
 */
public final class E07AtomicCounters {
    private final AtomicLong nextId = new AtomicLong();
    private final LongAdder processed = new LongAdder();

    /** Unique id per call, even across threads. */
    public String newPaymentId() {
        return "PAY-" + nextId.incrementAndGet();
    }

    public void markProcessed() {
        processed.increment();
    }

    public long processedCount() {
        return processed.sum();
    }
}
