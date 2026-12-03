package module15.p08_lru;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/** Thread-safety proofs for {@link P08LruCache}: see the "Thread safety" note on the class. */
class P08LruCacheThreadSafetyTest {

    @Test
    void sixteenThreadsMixingGetsAndPuts_listAndMapStayConsistent() throws Exception {
        P08LruCache<Integer, String> cache = new P08LruCache<>(50);
        AtomicInteger gets = new AtomicInteger();

        runTogether(16, t -> {
            ThreadLocalRandom random = ThreadLocalRandom.current();
            for (int i = 0; i < 5_000; i++) {
                int key = random.nextInt(200);
                if (random.nextBoolean()) {
                    cache.put(key, "v" + key);
                } else {
                    cache.get(key);                       // get also WRITES: it moves the entry to the front
                    gets.incrementAndGet();
                }
            }
        });

        List<Integer> keys = cache.keysMruFirst();
        assertTrue(cache.size() <= 50, "capacity respected");
        assertEquals(cache.size(), keys.size(), "linked list and map agree");
        assertEquals(keys.size(), new HashSet<>(keys).size(), "no key linked twice");
        assertEquals(gets.get(), cache.hits() + cache.misses(), "no hit/miss count lost");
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
