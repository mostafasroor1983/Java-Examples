package module09.p08_practice;

import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

/**
 * Exercise 1 (Semaphore admission control) - client for a PSP that allows at most N concurrent connections.
 * Reference solution.
 *
 * <p>Callers that cannot get a permit within the wait time are rejected (fail fast: map to 503 / retry (إعادة المحاولة) later) instead of
 * piling up. The permit is ALWAYS released in {@code finally}, even if the call throws. In-flight and peak counters make
 * the guarantee observable (and testable).
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code sealed ... permits} (Java 17): only the listed types may extend/implement it, so a switch over it can be exhaustive (شمولية: تغطية كل الحالات الممكنة).</li>
 *   <li>{@code incrementAndGet()} etc.: atomic {@code ++}/{@code --}/{@code +=} on Atomic* types.</li>
 *   <li>{@code updateAndGet(fn)}: atomic update with a function; it may run more than once, so keep it side-effect (أثر جانبي: تغيير حالة خارج الدالة) free.</li>
 *   <li>{@code Semaphore}: N permits to limit concurrency; release in {@code finally}; {@code tryAcquire} does not block.</li>
 *   <li>Interruption is a polite cancel request; after catching {@code InterruptedException}, restore it with {@code Thread.currentThread().interrupt()}.</li>
 * </ul>
 */
public final class Exercise1ConcurrencyLimitedClient {
    public static final class TooBusyException extends RuntimeException {
        private static final long serialVersionUID = 1L;

        public TooBusyException() {
            super("provider concurrency limit reached");
        }
    }

    private final Semaphore permits;
    private final Duration maxWait;
    private final AtomicInteger inFlight = new AtomicInteger();
    private final AtomicInteger peak = new AtomicInteger();
    private final AtomicInteger rejected = new AtomicInteger();

    public Exercise1ConcurrencyLimitedClient(int maxConcurrent, Duration maxWait) {
        if (maxConcurrent < 1) throw new IllegalArgumentException("maxConcurrent must be >= 1");
        this.permits = new Semaphore(maxConcurrent, true);
        this.maxWait = Objects.requireNonNull(maxWait);
    }

    public <T> T call(Supplier<T> providerCall) throws InterruptedException {
        if (!permits.tryAcquire(maxWait.toMillis(), TimeUnit.MILLISECONDS)) {
            rejected.incrementAndGet();
            throw new TooBusyException();
        }
        try {
            peak.accumulateAndGet(inFlight.incrementAndGet(), Math::max);
            return providerCall.get();
        } finally {
            inFlight.decrementAndGet();
            permits.release();
        }
    }

    public int peakInFlight() { return peak.get(); }

    public int rejectedCount() { return rejected.get(); }

    public int availablePermits() { return permits.availablePermits(); }
}
