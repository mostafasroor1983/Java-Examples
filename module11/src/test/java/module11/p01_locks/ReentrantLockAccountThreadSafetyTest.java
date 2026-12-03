package module11.p01_locks;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/** Thread-safety proofs for {@link ReentrantLockAccount}: see the "Thread safety" note on the class. */
class ReentrantLockAccountThreadSafetyTest {

    @Test
    void hundredWithdrawalsOfOne_fromFifty_onlyFiftySucceed() throws Exception {
        ReentrantLockAccount account = new ReentrantLockAccount(new BigDecimal("50"), false);
        AtomicInteger approved = new AtomicInteger();

        runTogether(100, t -> {
            if (account.tryWithdraw(BigDecimal.ONE, 5, TimeUnit.SECONDS)) {
                approved.incrementAndGet();
            }
        });

        assertEquals(50, approved.get());
        assertEquals(0, account.balance().signum());
    }

    @Test
    void stepByStep_awaitWithdrawWaitsForADeposit() throws Exception {
        ReentrantLockAccount account = new ReentrantLockAccount(BigDecimal.ZERO, false);
        AtomicReference<Boolean> withdrew = new AtomicReference<>();

        // 1. Not enough money: the withdrawal waits on the Condition (and releases the lock while waiting).
        Thread waiter = new Thread(() -> {
            try {
                withdrew.set(account.awaitWithdraw(new BigDecimal("100"), 10, TimeUnit.SECONDS));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        waiter.start();
        awaitParked(waiter);

        // 2. A deposit takes the (now free) lock and signals the waiter.
        account.deposit(new BigDecimal("100"));

        // 3. The waiter wakes up, re-checks the balance, and withdraws.
        waiter.join(5_000);
        assertEquals(Boolean.TRUE, withdrew.get());
        assertEquals(0, account.balance().signum());
    }

    @Test
    void theSameThreadCanTakeTheLockTwice() {
        ReentrantLockAccount account = new ReentrantLockAccount(BigDecimal.TEN, false);
        // audit() holds the lock and calls balance(), which locks again. A non-reentrant lock would hang here.
        assertTrue(account.audit().startsWith("balance=10"));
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
