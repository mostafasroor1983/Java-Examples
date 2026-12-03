package module04.p06_idempotency;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/** Thread-safety proofs for {@link IdempotencyCache}: see the "Thread safety" note on the class. */
class IdempotencyCacheThreadSafetyTest {

    private final AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));
    private final IdempotencyCache<String> cache = new IdempotencyCache<>(Duration.ofMinutes(10), now::get);

    @Test
    void sameKeyFrom32Threads_paymentRunsOnce_everyoneGetsTheSameReceipt() throws Exception {
        AtomicInteger charges = new AtomicInteger();
        Set<String> receipts = ConcurrentHashMap.newKeySet();

        runTogether(32, t -> receipts.add(cache.execute("pay-1", () -> "receipt-" + charges.incrementAndGet())));

        assertEquals(1, charges.get(), "the card was charged once");
        assertEquals(Set.of("receipt-1"), receipts, "all 32 callers got the same answer");
    }

    @Test
    void stepByStep_secondCallerWaitsForTheFirst_andNeverRunsItsOwnOperation() throws Exception {
        CountDownLatch firstIsCharging = new CountDownLatch(1);
        CountDownLatch finishCharge = new CountDownLatch(1);
        AtomicBoolean secondRan = new AtomicBoolean();
        AtomicReference<String> firstResult = new AtomicReference<>();
        AtomicReference<String> secondResult = new AtomicReference<>();

        // 1. The first caller starts charging and stays inside the operation.
        Thread first = new Thread(() -> firstResult.set(cache.execute("pay-1", () -> {
            firstIsCharging.countDown();
            await(finishCharge);
            return "first";
        })));
        first.start();
        firstIsCharging.await();

        // 2. A second caller with the same key arrives: it must wait, not charge again.
        Thread second = new Thread(() -> secondResult.set(cache.execute("pay-1", () -> {
            secondRan.set(true);
            return "second";
        })));
        second.start();
        awaitParked(second);
        assertTrue(second.isAlive(), "second caller is waiting for the key's lock");

        // 3. The first charge finishes; the second caller gets the stored result.
        finishCharge.countDown();
        first.join(5_000);
        second.join(5_000);
        assertEquals("first", secondResult.get());
        assertFalse(secondRan.get(), "the second operation never ran");
    }

    @Test
    void differentKeysAreIndependent_oneRunPerKey() throws Exception {
        AtomicInteger charges = new AtomicInteger();

        runTogether(64, t -> cache.execute("pay-" + (t % 8), () -> "receipt-" + charges.incrementAndGet()));

        assertEquals(8, charges.get(), "8 keys, 8 runs");
    }

    @Test
    void afterTheTtlExpires_manyThreadsStillTriggerExactlyOneNewRun() throws Exception {
        AtomicInteger charges = new AtomicInteger();
        cache.execute("pay-1", () -> "receipt-" + charges.incrementAndGet());
        now.set(now.get().plus(Duration.ofMinutes(11)));      // the stored answer is now expired

        runTogether(16, t -> cache.execute("pay-1", () -> "receipt-" + charges.incrementAndGet()));

        assertEquals(2, charges.get(), "one run before expiry, exactly one after");
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await();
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
