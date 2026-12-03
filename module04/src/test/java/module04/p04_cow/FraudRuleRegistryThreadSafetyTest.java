package module04.p04_cow;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/** Thread-safety proofs for {@link FraudRuleRegistry}: see the "Thread safety" note on the class. */
class FraudRuleRegistryThreadSafetyTest {

    @Test
    void readersAndWritersAtTheSameTime_noExceptionAndNoRuleLost() throws Exception {
        FraudRuleRegistry registry = new FraudRuleRegistry();
        AtomicInteger writersDone = new AtomicInteger();

        runTogether(8, t -> {
            if (t < 4) {                                  // 4 writers
                for (int i = 0; i < 250; i++) {
                    int limit = i;
                    registry.register(new FraudRuleRegistry.Rule("w" + t + "-" + i, a -> a.intValue() > limit));
                }
                writersDone.incrementAndGet();
            } else {                                      // 4 readers, iterating while the list changes
                while (writersDone.get() < 4) {
                    registry.evaluate(new BigDecimal("100"));
                }
            }
        });

        assertEquals(1000, registry.size());
    }

    @Test
    void stepByStep_evaluateKeepsReadingTheCopyItStartedWith() throws Exception {
        FraudRuleRegistry registry = new FraudRuleRegistry();
        CountDownLatch evaluating = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        registry.register(new FraudRuleRegistry.Rule("slow", amount -> {
            evaluating.countDown();
            try {
                release.await();
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
            return true;
        }));
        AtomicReference<List<String>> result = new AtomicReference<>();

        // 1. A reader starts evaluating and pauses inside the first rule.
        Thread reader = new Thread(() -> result.set(registry.evaluate(BigDecimal.TEN)));
        reader.start();
        evaluating.await();

        // 2. Meanwhile a writer adds a rule that rejects everything.
        registry.register(new FraudRuleRegistry.Rule("late", amount -> true));
        assertEquals(2, registry.size());

        // 3. The reader finishes on its old copy: it never sees "late", and it never crashes.
        release.countDown();
        reader.join(5_000);
        assertEquals(List.of("slow"), result.get());

        // 4. The next evaluation sees the new rule (the "slow" rule no longer blocks: the latch is open).
        assertEquals(List.of("slow", "late"), registry.evaluate(BigDecimal.TEN));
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
