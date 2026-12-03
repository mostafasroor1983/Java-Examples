package module04.p07_cache;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/** Thread-safety proofs for {@link FxRateCache}: see the "Thread safety" note on the class. */
class FxRateCacheThreadSafetyTest {

    private final Instant frozen = Instant.parse("2026-01-01T00:00:00Z");

    @Test
    void thirtyTwoMissesAtOnce_oneProviderCall() throws Exception {
        AtomicInteger providerCalls = new AtomicInteger();
        FxRateCache cache = new FxRateCache(pair -> {
            providerCalls.incrementAndGet();
            sleep(100);                                   // a slow remote call
            return new BigDecimal("3.6725");
        }, Duration.ofMinutes(1), () -> frozen);

        Set<BigDecimal> seen = ConcurrentHashMap.newKeySet();

        runTogether(32, t -> seen.add(cache.rate("USDAED")));

        assertEquals(1, providerCalls.get(), "single flight: the others waited for the same load");
        assertEquals(Set.of(new BigDecimal("3.6725")), seen);
    }

    @Test
    void aSlowPairDoesNotBlockOtherPairs() throws Exception {
        CountDownLatch release = new CountDownLatch(1);
        FxRateCache cache = new FxRateCache(pair -> {
            if (pair.equals("EURUSD")) {
                await(release);                           // EURUSD is stuck at the provider
            }
            return BigDecimal.ONE;
        }, Duration.ofMinutes(1), () -> frozen);

        Thread slow = new Thread(() -> cache.rate("EURUSD"));
        slow.start();
        awaitParked(slow);

        assertEquals(BigDecimal.ONE, cache.rate("GBPUSD"), "loads run outside the map lock, so this returns now");

        release.countDown();
        slow.join(5_000);
    }

    @Test
    void stepByStep_aFailedLoadFailsEveryWaiter_andIsNotCached() throws Exception {
        AtomicInteger providerCalls = new AtomicInteger();
        CountDownLatch loading = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        FxRateCache cache = new FxRateCache(pair -> {
            if (providerCalls.incrementAndGet() == 1) {
                loading.countDown();
                await(release);
                throw new IllegalStateException("provider down");
            }
            return new BigDecimal("3.6725");
        }, Duration.ofMinutes(1), () -> frozen);
        AtomicReference<Throwable> firstError = new AtomicReference<>();
        AtomicReference<Throwable> secondError = new AtomicReference<>();

        // 1. The first caller starts the load, which hangs at the provider.
        Thread first = new Thread(() -> catchInto(firstError, () -> cache.rate("USDAED")));
        first.start();
        loading.await();

        // 2. A second caller joins the SAME load instead of starting another one.
        Thread second = new Thread(() -> catchInto(secondError, () -> cache.rate("USDAED")));
        second.start();
        awaitParked(second);

        // 3. The load fails: both callers see the failure; the provider was called once.
        release.countDown();
        first.join(5_000);
        second.join(5_000);
        assertInstanceOf(IllegalStateException.class, firstError.get());
        assertInstanceOf(IllegalStateException.class, secondError.get());
        assertEquals(1, providerCalls.get());

        // 4. The failure was not cached: the next call loads again and succeeds.
        assertEquals(new BigDecimal("3.6725"), cache.rate("USDAED"));
        assertEquals(2, providerCalls.get());
    }

    private static void catchInto(AtomicReference<Throwable> into, Runnable action) {
        try {
            action.run();
        } catch (Throwable e) {
            into.set(e);
        }
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await();
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    // ---- helpers ---------------------------------------------------------------------------------------------

    interface Task {
        void run(int thread) throws Exception;
    }

    /** Starts {@code threads} threads that all begin at the same moment, then waits for all of them (max 10 s). */
    private static void runTogether(int threads, Task task) throws InterruptedException {
        CountDownLatch start = new CountDownLatch(1);
        List<Thread> started = new ArrayList<>();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        for (int i = 0; i < threads; i++) {
            int id = i;
            Thread t = new Thread(() -> {
                try {
                    start.await();
                    task.run(id);
                } catch (Throwable e) {
                    failure.compareAndSet(null, e);
                }
            });
            started.add(t);
            t.start();
        }
        start.countDown();
        for (Thread t : started) {
            t.join(10_000);
            assertFalse(t.isAlive(), "a thread is stuck (deadlock?)");
        }
        if (failure.get() != null) {
            fail(failure.get());
        }
    }

    /** Waits until {@code t} is parked: blocked on a lock, or waiting for a signal. */
    private static void awaitParked(Thread t) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (t.getState() != Thread.State.BLOCKED && t.getState() != Thread.State.WAITING
                && t.getState() != Thread.State.TIMED_WAITING) {
            assertTrue(System.nanoTime() < deadline, "thread never started waiting: " + t.getState());
            Thread.sleep(1);
        }
    }
}
