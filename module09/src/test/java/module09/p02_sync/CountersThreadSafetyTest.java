package module09.p02_sync;

import module09.p02_sync.Counters.Counter;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;

/** Thread-safety proofs for {@link Counters}: see the "Thread safety" note on the class. */
class CountersThreadSafetyTest {

    private static final int THREADS = 8;
    private static final int INCREMENTS = 50_000;
    private static final long EXPECTED = (long) THREADS * INCREMENTS;

    private static long countWith(Counter counter) throws InterruptedException {
        runTogether(THREADS, t -> {
            for (int i = 0; i < INCREMENTS; i++) {
                counter.increment();
            }
        });
        return counter.value();
    }

    @Test
    void good_synchronizedAtomicAndAdderCountersNeverLoseAnIncrement() throws Exception {
        assertEquals(EXPECTED, countWith(new Counters.SynchronizedCounter()), "lock");
        assertEquals(EXPECTED, countWith(new Counters.AtomicCounter()), "CAS");
        assertEquals(EXPECTED, countWith(new Counters.AdderCounter()), "striped cells");
    }

    @Test
    void bad_plainCounterLosesIncrements() throws Exception {
        assertTrue(losesUpdates(Counters.UnsafeCounter::new), "count++ = read, add, write: threads overwrite each other");
    }

    @Test
    void bad_volatileCounterStillLosesIncrements() throws Exception {
        assertTrue(losesUpdates(Counters.VolatileCounter::new), "volatile = visible, NOT atomic");
    }

    /** A race depends on timing, so try up to 20 rounds; it normally shows up in the first one. */
    private static boolean losesUpdates(Supplier<Counter> newCounter) throws InterruptedException {
        for (int round = 0; round < 20; round++) {
            if (countWith(newCounter.get()) < EXPECTED) {
                return true;
            }
        }
        return false;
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
