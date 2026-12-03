package module11.p01_locks;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/** Thread-safety proofs for {@link ReadWriteFxCache}: see the "Thread safety" note on the class. */
class ReadWriteFxCacheThreadSafetyTest {

    private static Map<String, BigDecimal> rates(int pairs, int value) {
        Map<String, BigDecimal> map = new HashMap<>();
        for (int i = 0; i < pairs; i++) {
            map.put("PAIR-" + i, BigDecimal.valueOf(value));
        }
        return map;
    }

    @Test
    void readersNeverSeeAnEmptyOrHalfFilledMap() throws Exception {
        ReadWriteFxCache cache = new ReadWriteFxCache();
        cache.refresh(rates(50, 0));
        AtomicBoolean writerDone = new AtomicBoolean();
        AtomicInteger wrongSizes = new AtomicInteger();

        runTogether(5, t -> {
            if (t == 0) {                                 // writer: clear() then putAll() each time
                for (int i = 1; i <= 2_000; i++) {
                    cache.refresh(rates(50, i));
                }
                writerDone.set(true);
            } else {                                      // 4 readers at the same time
                while (!writerDone.get()) {
                    if (cache.size() != 50) {
                        wrongSizes.incrementAndGet();
                    }
                }
            }
        });

        assertEquals(0, wrongSizes.get(), "clear + putAll happened as one step for readers");
    }

    @Test
    void refreshAndRead_alwaysReadsItsOwnUpdate_evenWithOtherWriters() throws Exception {
        ReadWriteFxCache cache = new ReadWriteFxCache();
        AtomicInteger wrongReads = new AtomicInteger();

        runTogether(4, t -> {
            for (int i = 0; i < 2_000; i++) {
                if (t == 0) {
                    // downgrade: write lock -> read lock, so no other writer can run before our read
                    if (cache.refreshAndRead(rates(5, 2), "PAIR-0").intValue() != 2) {
                        wrongReads.incrementAndGet();
                    }
                } else {
                    cache.refresh(rates(5, 1));           // other writers keep writing 1
                }
            }
        });

        assertEquals(0, wrongReads.get());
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
