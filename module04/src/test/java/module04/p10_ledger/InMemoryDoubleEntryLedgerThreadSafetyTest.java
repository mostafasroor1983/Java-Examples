package module04.p10_ledger;

import module04.p10_ledger.InMemoryDoubleEntryLedger.Result;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/** Thread-safety proofs for {@link InMemoryDoubleEntryLedger}: see the "Thread safety" note on the class. */
class InMemoryDoubleEntryLedgerThreadSafetyTest {

    private static final List<String> ACCOUNTS = List.of("A", "B", "C");
    private static final BigDecimal OPENING = new BigDecimal("1000");
    private static final BigDecimal TOTAL = new BigDecimal("3000");

    private InMemoryDoubleEntryLedger ledgerWithThreeAccounts() {
        InMemoryDoubleEntryLedger ledger = new InMemoryDoubleEntryLedger();
        ACCOUNTS.forEach(id -> ledger.open(id, OPENING));
        return ledger;
    }

    private static BigDecimal sum(Map<String, BigDecimal> balances) {
        return balances.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Test
    void randomTransfersFromEightThreads_moneyIsNeverCreatedOrLost() throws Exception {
        InMemoryDoubleEntryLedger ledger = ledgerWithThreeAccounts();
        AtomicInteger refs = new AtomicInteger();
        AtomicInteger writersDone = new AtomicInteger();
        AtomicBoolean snapshotWasWrong = new AtomicBoolean();

        runTogether(9, t -> {
            if (t == 8) {                                 // an auditor taking snapshots during the transfers
                while (writersDone.get() < 8) {
                    if (sum(ledger.snapshot()).compareTo(TOTAL) != 0) {
                        snapshotWasWrong.set(true);
                    }
                }
                return;
            }
            ThreadLocalRandom random = ThreadLocalRandom.current();
            for (int i = 0; i < 500; i++) {
                String from = ACCOUNTS.get(random.nextInt(3));
                String to = ACCOUNTS.get((ACCOUNTS.indexOf(from) + 1 + random.nextInt(2)) % 3);
                ledger.transfer("tx-" + refs.incrementAndGet(), from, to, new BigDecimal(1 + random.nextInt(50)));
            }
            writersDone.incrementAndGet();
        });

        assertFalse(snapshotWasWrong.get(), "no snapshot ever saw money in flight");
        assertEquals(0, TOTAL.compareTo(sum(ledger.snapshot())));
        ACCOUNTS.forEach(id -> assertTrue(ledger.entriesExplainBalance(id, OPENING), id + ": entries match balance"));
    }

    @Test
    void oppositeTransfersAtTheSameTime_doNotDeadlock() throws Exception {
        InMemoryDoubleEntryLedger ledger = ledgerWithThreeAccounts();

        // runTogether fails the test if a thread is still stuck after 10 s.
        runTogether(2, t -> {
            for (int i = 0; i < 5_000; i++) {
                if (t == 0) {
                    ledger.transfer("ab-" + i, "A", "B", BigDecimal.ONE);
                } else {
                    ledger.transfer("ba-" + i, "B", "A", BigDecimal.ONE);
                }
            }
        });

        assertEquals(0, TOTAL.compareTo(sum(ledger.snapshot())));
    }

    @Test
    void theSameTransferReferenceFrom16Threads_isPostedOnce() throws Exception {
        InMemoryDoubleEntryLedger ledger = ledgerWithThreeAccounts();
        AtomicInteger posted = new AtomicInteger();
        AtomicInteger duplicates = new AtomicInteger();

        runTogether(16, t -> {
            Result result = ledger.transfer("tx-1", "A", "B", BigDecimal.TEN);
            (result == Result.POSTED ? posted : duplicates).incrementAndGet();
        });

        assertEquals(1, posted.get());
        assertEquals(15, duplicates.get());
        assertEquals(0, new BigDecimal("990").compareTo(ledger.snapshot().get("A")));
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
