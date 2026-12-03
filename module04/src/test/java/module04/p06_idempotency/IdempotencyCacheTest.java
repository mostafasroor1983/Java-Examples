package module04.p06_idempotency;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class IdempotencyCacheTest {

    @Test
    void executesOnceWithinTtlThenAgainAfterExpiry() {
        AtomicReference<Instant> clock = new AtomicReference<>(Instant.EPOCH);
        IdempotencyCache<String> cache = new IdempotencyCache<>(Duration.ofSeconds(60), clock::get);
        AtomicInteger calls = new AtomicInteger();

        assertEquals("r1", cache.execute("key", () -> "r" + calls.incrementAndGet()));
        assertEquals(1, calls.get());

        assertEquals("r1", cache.execute("key", () -> "r" + calls.incrementAndGet()));
        assertEquals(1, calls.get());

        assertEquals("r1", cache.peek("key").orElseThrow());

        //I walked the clock ahead 61 seconds, clock of cached key is after now => peak will remove the key from chm
        clock.set(Instant.EPOCH.plusSeconds(61));
        assertTrue(cache.peek("key").isEmpty());

        assertEquals("r2", cache.execute("key", () -> "r" + calls.incrementAndGet()));
    }

    @Test
    void purgeRemovesExpiredOnly() {
        AtomicReference<Instant> clock = new AtomicReference<>(Instant.EPOCH);
        IdempotencyCache<Integer> cache = new IdempotencyCache<>(Duration.ofSeconds(10), clock::get);

        cache.execute("old", () -> 1); // old=>1
        clock.set(Instant.EPOCH.plusSeconds(5));

        cache.execute("new", () -> 2); // new=>2
        clock.set(Instant.EPOCH.plusSeconds(11));
        assertEquals(2, cache.size());

        assertEquals(1, cache.purgeExpired());
        assertEquals(1, cache.size());
        assertEquals(2, cache.peek("new").orElseThrow());
    }

    @Test
    void rejectsBadKeysAndTtl() {
        IdempotencyCache<String> cache = new IdempotencyCache<>(Duration.ofSeconds(1), Instant::now);
        assertThrows(IllegalArgumentException.class, () -> cache.execute(" ", () -> "x"));
        assertThrows(IllegalArgumentException.class, () -> cache.execute("x".repeat(129), () -> "x"));
        assertThrows(IllegalArgumentException.class, () -> new IdempotencyCache<>(Duration.ZERO, Instant::now));
    }

    @Test
    void concurrentCallersWithSameKeyExecuteOperationExactlyOnce() throws Exception {
        IdempotencyCache<Integer> cache = new IdempotencyCache<>(Duration.ofMinutes(1), Instant::now);
        AtomicInteger executions = new AtomicInteger();
        int threads = 32;

        ExecutorService pool = Executors.newFixedThreadPool(threads);

        CountDownLatch start = new CountDownLatch(1), done = new CountDownLatch(threads);

        Integer[] results = new Integer[threads];

        for (int t = 0; t < threads; t++) {
            int idx = t;
            pool.submit(() -> {
                try {
                    start.await();
                    // We are trying to process the same reuest with the same idempotent key "pay-123"
                    // => one record in cache and one call for operation executions::incrementAndGet
                    results[idx] = cache.execute("pay-123", executions::incrementAndGet);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    done.countDown();
                }
            });
        }

        start.countDown();
        assertTrue(done.await(10, TimeUnit.SECONDS));
        pool.shutdown();
        assertEquals(1, executions.get());
        for (Integer r : results) assertEquals(1, r);
    }
}
