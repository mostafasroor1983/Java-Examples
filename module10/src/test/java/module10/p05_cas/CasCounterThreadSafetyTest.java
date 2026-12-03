package module10.p05_cas;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/** Thread-safety proofs for {@link CasCounter}: see the "Thread safety" note on the class. */
class CasCounterThreadSafetyTest {

    @Test
    void eightThreadsIncrementing_noIncrementLost() throws Exception {
        CasCounter counter = new CasCounter();

        runTogether(8, t -> {
            for (int i = 0; i < 10_000; i++) {
                counter.increment();
            }
        });

        assertEquals(80_000, counter.get());
        // casFailures() > 0 just means threads collided and retried; the total is still exact.
        assertTrue(counter.casFailures() >= 0);
    }

    @Test
    void addIfUnder_concurrentAddsNeverPassTheCap() throws Exception {
        CasCounter counter = new CasCounter();
        AtomicInteger accepted = new AtomicInteger();

        runTogether(100, t -> {
            if (counter.addIfUnder(7, 500)) {
                accepted.incrementAndGet();
            }
        });

        assertEquals(71, accepted.get(), "71 x 7 = 497; a 72nd would make 504");
        assertEquals(497, counter.get());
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
