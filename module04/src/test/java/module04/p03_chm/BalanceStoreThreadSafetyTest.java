package module04.p03_chm;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/** Thread-safety proofs for {@link BalanceStore}: see the "Thread safety" note on the class. */
class BalanceStoreThreadSafetyTest {

    @Test
    void good_concurrentCreditsAreNeverLost() throws Exception {
        BalanceStore store = new BalanceStore();
        store.open("A", BigDecimal.ZERO);

        runTogether(16, t -> {
            for (int i = 0; i < 500; i++) {
                store.credit("A", BigDecimal.ONE);
            }
        });

        assertEquals(0, new BigDecimal("8000").compareTo(store.balance("A").orElseThrow()), "16 x 500 credits of 1");
    }

    @Test
    void good_concurrentDebitsNeverOverdraw() throws Exception {
        BalanceStore store = new BalanceStore();
        store.open("A", new BigDecimal("20"));
        AtomicInteger approved = new AtomicInteger();

        runTogether(40, t -> {
            try {
                store.debit("A", BigDecimal.ONE);
                approved.incrementAndGet();
            } catch (BalanceStore.InsufficientFundsException expected) {
                // declined: check and subtract were one atomic step
            }
        });

        assertEquals(20, approved.get(), "only the money that existed was spent");
        assertEquals(0, store.balance("A").orElseThrow().signum());
    }

    @Test
    void good_optimisticDebitsRetryAndNeverOverdraw() throws Exception {
        BalanceStore store = new BalanceStore();
        store.open("A", new BigDecimal("100"));
        AtomicInteger approved = new AtomicInteger();

        runTogether(200, t -> {
            if (store.debitOptimistic("A", BigDecimal.ONE)) {
                approved.incrementAndGet();
            }
        });

        assertEquals(100, approved.get());
        assertEquals(0, store.balance("A").orElseThrow().signum());
    }

    @Test
    void good_openingTheSameAccountTwiceAtOnce_onlyOneWins() throws Exception {
        BalanceStore store = new BalanceStore();
        AtomicInteger opened = new AtomicInteger();

        runTogether(16, t -> {
            try {
                store.open("A", new BigDecimal(t));
                opened.incrementAndGet();
            } catch (IllegalStateException alreadyExists) {
                // putIfAbsent: exactly one caller sees "absent"
            }
        });

        assertEquals(1, opened.get());
    }

    @Test
    void bad_brokenStoreLosesCredits_goodStoreDoesNot() throws Exception {
        int threads = 8;
        int creditsEach = 5_000;
        BigDecimal expected = new BigDecimal(threads * creditsEach);
        boolean lostSomething = false;

        // A race is timing-dependent, so give it up to 20 rounds to show up (it usually does in the first).
        for (int round = 0; round < 20 && !lostSomething; round++) {
            BrokenBalanceStore broken = new BrokenBalanceStore();
            broken.open("A", BigDecimal.ZERO);
            runTogether(threads, t -> {
                for (int i = 0; i < creditsEach; i++) {
                    broken.credit("A", BigDecimal.ONE);
                }
            });
            lostSomething = broken.balance("A").compareTo(expected) < 0;
        }
        assertTrue(lostSomething, "get-then-put lost at least one credit");

        BalanceStore good = new BalanceStore();
        good.open("A", BigDecimal.ZERO);
        runTogether(threads, t -> {
            for (int i = 0; i < creditsEach; i++) {
                good.credit("A", BigDecimal.ONE);
            }
        });
        assertEquals(0, expected.compareTo(good.balance("A").orElseThrow()), "merge() never loses a credit");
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
