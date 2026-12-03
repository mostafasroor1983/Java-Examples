package module09.p02_sync;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/** Thread-safety proofs for {@link Account}: see the "Thread safety" note on the class. */
class AccountThreadSafetyTest {

    @Test
    void twoHundredWithdrawalsOfOne_fromABalanceOf100_onlyHundredSucceed() throws Exception {
        Account account = new Account("A", new BigDecimal("100"));
        AtomicInteger approved = new AtomicInteger();

        runTogether(200, t -> {
            if (account.withdraw(BigDecimal.ONE)) {
                approved.incrementAndGet();
            }
        });

        assertEquals(100, approved.get());
        assertEquals(0, account.balance().signum(), "never negative");
    }

    @Test
    void concurrentDepositsAreNeverLost() throws Exception {
        Account account = new Account("A", BigDecimal.ZERO);

        runTogether(16, t -> {
            for (int i = 0; i < 1_000; i++) {
                account.deposit(BigDecimal.ONE);
            }
        });

        assertEquals(0, new BigDecimal("16000").compareTo(account.balance()));
    }

    @Test
    void oppositeTransfersAtTheSameTime_doNotDeadlock_andKeepTheTotal() throws Exception {
        Account a = new Account("A", new BigDecimal("10000"));
        Account b = new Account("B", new BigDecimal("10000"));

        // Without lock ordering, A->B holds A and waits for B while B->A holds B and waits for A: stuck forever.
        runTogether(2, t -> {
            for (int i = 0; i < 5_000; i++) {
                if (t == 0) {
                    Account.transfer(a, b, BigDecimal.ONE);
                } else {
                    Account.transfer(b, a, BigDecimal.ONE);
                }
            }
        });

        assertEquals(0, new BigDecimal("20000").compareTo(a.balance().add(b.balance())));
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
