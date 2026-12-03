package module15.p07_ratelimiter;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/** Thread-safety proofs for {@link P07TokenBucketRateLimiter}: see the "Thread safety" note on the class. */
class P07TokenBucketRateLimiterThreadSafetyTest {

    @Test
    void sixtyFourThreads_neverSpendMoreThanTheBucketHolds() throws Exception {
        AtomicLong clock = new AtomicLong();              // frozen: no refill during the test
        P07TokenBucketRateLimiter limiter = new P07TokenBucketRateLimiter(100, 10, clock::get);
        AtomicInteger granted = new AtomicInteger();

        runTogether(64, t -> {
            for (int i = 0; i < 10; i++) {
                if (limiter.tryAcquire()) {
                    granted.incrementAndGet();
                }
            }
        });

        assertEquals(100, granted.get(), "640 attempts, 100 tokens");
    }

    @Test
    void afterARefill_concurrentCallersShareExactlyTheNewTokens() throws Exception {
        AtomicLong clock = new AtomicLong();
        P07TokenBucketRateLimiter limiter = new P07TokenBucketRateLimiter(100, 10, clock::get);
        while (limiter.tryAcquire()) {
            // empty the bucket
        }
        clock.addAndGet(TimeUnit.SECONDS.toNanos(1));     // 1 s at 10 tokens/s = 10 new tokens
        AtomicInteger granted = new AtomicInteger();

        runTogether(32, t -> {
            if (limiter.tryAcquire()) {
                granted.incrementAndGet();
            }
        });

        assertEquals(10, granted.get());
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
