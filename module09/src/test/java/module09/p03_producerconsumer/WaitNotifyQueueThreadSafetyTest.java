package module09.p03_producerconsumer;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/** Thread-safety proofs for {@link WaitNotifyQueue}: see the "Thread safety" note on the class. */
class WaitNotifyQueueThreadSafetyTest {

    @Test
    void fourProducersFourConsumers_everyItemDeliveredExactlyOnce_capacityNeverExceeded() throws Exception {
        WaitNotifyQueue<Integer> queue = new WaitNotifyQueue<>(8);
        Set<Integer> received = ConcurrentHashMap.newKeySet();
        AtomicInteger duplicates = new AtomicInteger();
        AtomicInteger largestSize = new AtomicInteger();

        runTogether(8, t -> {
            if (t < 4) {
                for (int i = 0; i < 1_000; i++) {
                    queue.put(t * 1_000 + i);             // every item is unique
                }
            } else {
                for (int i = 0; i < 1_000; i++) {
                    if (!received.add(queue.take())) {
                        duplicates.incrementAndGet();
                    }
                    largestSize.accumulateAndGet(queue.size(), Math::max);
                }
            }
        });

        assertEquals(4_000, received.size(), "nothing lost");
        assertEquals(0, duplicates.get(), "nothing delivered twice");
        assertTrue(largestSize.get() <= 8, "never more than the capacity");
    }

    @Test
    void stepByStep_putWaitsWhileFull_andContinuesAfterATake() throws Exception {
        WaitNotifyQueue<String> queue = new WaitNotifyQueue<>(1);
        queue.put("first");

        Thread producer = new Thread(() -> {
            try {
                queue.put("second");                      // full: must wait
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        producer.start();
        awaitParked(producer);
        assertTrue(producer.isAlive(), "producer is waiting for space");

        assertEquals("first", queue.take());              // makes space and calls notifyAll()
        producer.join(5_000);
        assertFalse(producer.isAlive());
        assertEquals("second", queue.take());
    }

    @Test
    void stepByStep_takeWaitsWhileEmpty_andContinuesAfterAPut() throws Exception {
        WaitNotifyQueue<String> queue = new WaitNotifyQueue<>(1);
        AtomicReference<String> taken = new AtomicReference<>();

        Thread consumer = new Thread(() -> {
            try {
                taken.set(queue.take());                  // empty: must wait
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        consumer.start();
        awaitParked(consumer);

        queue.put("payment-1");
        consumer.join(5_000);
        assertEquals("payment-1", taken.get());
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
