package module04.p08_ratelimiter;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/** Thread-safety proofs for {@link SlidingWindowRateLimiter}: see the "Thread safety" note on the class. */
class SlidingWindowRateLimiterThreadSafetyTest {

    private final Instant frozen = Instant.parse("2026-01-01T00:00:00Z");

    @Test
    void sixtyFourThreadsOnOneKey_exactlyTheLimitIsAllowed() throws Exception {
        SlidingWindowRateLimiter limiter = new SlidingWindowRateLimiter(10, Duration.ofSeconds(1), () -> frozen);
        AtomicInteger allowed = new AtomicInteger();

        runTogether(64, t -> {
            if (limiter.tryAcquire("card-1")) {
                allowed.incrementAndGet();
            }
        });

        assertEquals(10, allowed.get(), "evict, check and add happen as one step per key");
    }

    @Test
    void eachKeyHasItsOwnLimit() throws Exception {
        SlidingWindowRateLimiter limiter = new SlidingWindowRateLimiter(3, Duration.ofSeconds(1), () -> frozen);
        Map<String, AtomicInteger> allowed = new ConcurrentHashMap<>();

        runTogether(100, t -> {
            String key = "card-" + (t % 5);
            if (limiter.tryAcquire(key)) {
                allowed.computeIfAbsent(key, k -> new AtomicInteger()).incrementAndGet();
            }
        });

        assertEquals(5, allowed.size());
        allowed.values().forEach(count -> assertEquals(3, count.get()));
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
