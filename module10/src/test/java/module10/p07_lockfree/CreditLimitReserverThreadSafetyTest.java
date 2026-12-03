package module10.p07_lockfree;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/** Thread-safety proofs for {@link CreditLimitReserver}: see the "Thread safety" note on the class. */
class CreditLimitReserverThreadSafetyTest {

    @Test
    void twoHundredReservationsAtOnce_neverExceedTheLimit() throws Exception {
        CreditLimitReserver reserver = new CreditLimitReserver(1_000);
        AtomicInteger accepted = new AtomicInteger();

        runTogether(200, t -> {
            if (reserver.tryReserve(7)) {
                accepted.incrementAndGet();
            }
        });

        assertEquals(142, accepted.get(), "142 x 7 = 994; one more would be 1001");
        assertEquals(994, reserver.reserved());
    }

    @Test
    void reserveAndReleaseFromManyThreads_endsAtZero_andNeverPassesTheLimit() throws Exception {
        CreditLimitReserver reserver = new CreditLimitReserver(100);
        AtomicBoolean overLimit = new AtomicBoolean();

        runTogether(8, t -> {
            for (int i = 0; i < 10_000; i++) {
                if (reserver.tryReserve(10)) {
                    if (reserver.reserved() > 100) {
                        overLimit.set(true);
                    }
                    reserver.release(10);
                }
            }
        });

        assertFalse(overLimit.get());
        assertEquals(0, reserver.reserved());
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
