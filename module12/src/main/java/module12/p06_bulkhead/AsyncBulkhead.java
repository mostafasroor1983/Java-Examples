package module12.p06_bulkhead;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.Supplier;

/**
 * Bulkhead (عزل الموارد كحواجز السفينة لمنع انتشار العطل) for async calls to one downstream (الخدمة التالية التي نستدعيها) (e.g. a card scheme (شبكة البطاقات مثل Visa وMastercard) gateway that allows 50 concurrent connections).
 *
 * <p>Async code has no natural back-pressure: {@code supplyAsync} happily starts 100,000 calls, the downstream
 * collapses, and every caller times out. A bulkhead caps IN-FLIGHT calls with a {@link Semaphore} and fails fast when
 * full ({@link BulkheadFullException}), so the caller can return 429/503 with Retry-After or shed low-priority traffic.
 * One slow dependency then cannot exhaust resources needed by the others (the name comes from ship compartments).
 *
 * <p>The permit is released in {@code whenComplete} on EVERY outcome: success, failure, cancellation (الإلغاء), and a supplier
 * that throws before returning a future. A leaked permit slowly shrinks capacity to zero, an outage (انقطاع الخدمة) that builds up over days.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code sealed ... permits} (Java 17): only the listed types may extend/implement it, so a switch over it can be exhaustive (شمولية: تغطية كل الحالات الممكنة).</li>
 *   <li>{@code LongAdder}: striped counter (تقسيم القفل/العداد إلى شرائح لتقليل التنافس), faster than AtomicLong under contention (تنافس الخيوط على المورد نفسه); {@code sum()} is not a snapshot (لقطة متسقة للحالة في لحظة واحدة).</li>
 *   <li>{@code Semaphore}: N permits to limit concurrency; release in {@code finally}; {@code tryAcquire} does not block.</li>
 *   <li>{@code whenComplete}: side effect (أثر جانبي: تغيير حالة خارج الدالة) on completion; does not change the result.</li>
 *   <li>{@code completedFuture}/{@code failedFuture}: futures that are already done, handy for fallbacks (بديل احتياطي عند الفشل) and tests.</li>
 * </ul>
 */
public final class AsyncBulkhead {
    public static final class BulkheadFullException extends RuntimeException {
        public BulkheadFullException(String name) {
            super("bulkhead '" + name + "' full");
        }
    }

    private final String name;
    private final int maxConcurrent;
    private final Semaphore permits;
    private final LongAdder rejected = new LongAdder();

    public AsyncBulkhead(String name, int maxConcurrent) {
        if (maxConcurrent < 1) throw new IllegalArgumentException("maxConcurrent must be >= 1");
        this.name = Objects.requireNonNull(name);
        this.maxConcurrent = maxConcurrent;
        this.permits = new Semaphore(maxConcurrent);
    }

    public <T> CompletableFuture<T> call(Supplier<CompletableFuture<T>> work) {
        if (!permits.tryAcquire()) {
            rejected.increment();
            return CompletableFuture.failedFuture(new BulkheadFullException(name));
        }
        CompletableFuture<T> f;
        try {
            f = work.get();
        } catch (RuntimeException e) {
            permits.release();
            return CompletableFuture.failedFuture(e);
        }
        return f.whenComplete((v, e) -> permits.release());
    }

    public int inFlight() {
        return maxConcurrent - permits.availablePermits();
    }

    public long rejectedCount() {
        return rejected.sum();
    }
}
