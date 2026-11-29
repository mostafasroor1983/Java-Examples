package module13.p03_throttling;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

/**
 * Month-end statement generation: one task per account (10k+ accounts), each blocking on a DB query.
 *
 * <p>Virtual threads (خيوط افتراضية خفيفة تديرها JVM) (Java 21 final; preview in 19 and 20 via JEP 425/436) make "one thread per account" cheap: blocked
 * tasks unmount from their carrier. But the DATABASE does not get cheaper: the connection pool has, say, 20 connections.
 * 10,000 virtual threads hammering a 20-connection pool means 9,980 threads waiting inside the pool with opaque
 * timeouts (مهلة زمنية قصوى). The fix is explicit admission control: a {@link Semaphore} sized to the downstream (الخدمة التالية التي نستدعيها) capacity.
 *
 * <p>Behaviour:
 * <ul>
 *   <li>At most {@code maxConcurrent} tasks run the blocking call at once (measured via {@link #maxObservedInFlight}).</li>
 *   <li>A task that cannot get a permit within {@code acquireTimeout} fails fast with {@code ADMISSION_TIMEOUT}
 *   instead of queueing forever (load shedding (رفض الحمل الزائد لحماية النظام) for interactive paths; batch jobs use a generous timeout).</li>
 *   <li>One account failing does not abort the batch: per-account outcomes are returned for a rerun of the failures only.</li>
 * </ul>
 * Do NOT use a fixed pool of virtual threads to limit concurrency: pooling virtual threads defeats their purpose.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code sealed ... permits} (Java 17): only the listed types may extend/implement it, so a switch over it can be exhaustive (شمولية: تغطية كل الحالات الممكنة).</li>
 *   <li>{@code incrementAndGet()} etc.: atomic {@code ++}/{@code --}/{@code +=} on Atomic* types.</li>
 *   <li>{@code updateAndGet(fn)}: atomic update with a function; it may run more than once, so keep it side-effect (أثر جانبي: تغيير حالة خارج الدالة) free.</li>
 *   <li>{@code Semaphore}: N permits to limit concurrency; release in {@code finally}; {@code tryAcquire} does not block.</li>
 *   <li>{@code newVirtualThreadPerTaskExecutor()} (Java 21): one virtual thread per task; {@code close()} waits for all tasks.</li>
 *   <li>Interruption is a polite cancel request; after catching {@code InterruptedException}, restore it with {@code Thread.currentThread().interrupt()}.</li>
 *   <li>Async failures arrive wrapped in {@code CompletionException}/{@code ExecutionException}; use {@code getCause()}.</li>
 *   <li>try-with-resources: closes resources in reverse order; a failure in {@code close()} is added as a suppressed exception (استثناء مكبوت مرفق بالاستثناء الأساسي).</li>
 *   <li>{@code getCause()}: the original exception; always pass it on when wrapping ({@code new X(msg, cause)}).</li>
 *   <li>Bit tricks: {@code >>>} is an unsigned shift; {@code Integer.bitCount}/{@code numberOfLeadingZeros} work on raw bits.</li>
 * </ul>
 */
public final class BoundedVirtualFanOut {
    public sealed interface Outcome<R> {
        record Ok<R>(R value) implements Outcome<R> { }

        record Failed<R>(String reason) implements Outcome<R> { }
    }

    private final Semaphore permits;
    private final Duration acquireTimeout;
    private final AtomicInteger inFlight = new AtomicInteger();
    private final AtomicInteger maxInFlight = new AtomicInteger();

    public BoundedVirtualFanOut(int maxConcurrent, Duration acquireTimeout) {
        if (maxConcurrent < 1) throw new IllegalArgumentException("maxConcurrent must be >= 1");
        this.permits = new Semaphore(maxConcurrent, true); // fair: FIFO admission, no starvation (تجويع: خيط لا يحصل على المورد أبداً) of early accounts
        this.acquireTimeout = Objects.requireNonNull(acquireTimeout);
    }

    /** Runs {@code work} for every key on its own virtual thread; returns outcomes in input order. */
    public <K, R> Map<K, Outcome<R>> run(List<K> keys, Function<K, R> work) throws InterruptedException {
        Map<K, Future<Outcome<R>>> futures = new LinkedHashMap<>();
        try (ExecutorService vt = Executors.newVirtualThreadPerTaskExecutor()) {
            for (K key : keys) futures.put(key, vt.submit(() -> guarded(key, work)));
        } // close() waits for every task: no orphaned (يتيم: متروك بلا مالك أو متابعة) threads after run() returns
        Map<K, Outcome<R>> out = new LinkedHashMap<>();
        for (var e : futures.entrySet()) {
            try {
                out.put(e.getKey(), e.getValue().get());
            } catch (java.util.concurrent.ExecutionException ex) {
                out.put(e.getKey(), new Outcome.Failed<>("UNEXPECTED: " + ex.getCause().getClass().getSimpleName()));
            }
        }
        return out;
    }

    private <K, R> Outcome<R> guarded(K key, Function<K, R> work) throws InterruptedException {
        if (!permits.tryAcquire(acquireTimeout.toNanos(), TimeUnit.NANOSECONDS)) {
            return new Outcome.Failed<>("ADMISSION_TIMEOUT");
        }
        try {
            maxInFlight.accumulateAndGet(inFlight.incrementAndGet(), Math::max);
            return new Outcome.Ok<>(work.apply(key));
        } catch (RuntimeException e) {
            return new Outcome.Failed<>(e.getClass().getSimpleName()); // no message: may contain customer data
        } finally {
            inFlight.decrementAndGet();
            permits.release();
        }
    }

    public int maxObservedInFlight() {
        return maxInFlight.get();
    }

    public static <K, R> List<K> failedKeys(Map<K, Outcome<R>> outcomes) {
        List<K> failed = new ArrayList<>();
        outcomes.forEach((k, o) -> {
            if (o instanceof Outcome.Failed<R>) failed.add(k);
        });
        return failed;
    }
}
