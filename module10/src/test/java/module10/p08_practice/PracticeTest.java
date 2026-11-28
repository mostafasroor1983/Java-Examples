package module10.p08_practice;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.LongAdder;

import static org.junit.jupiter.api.Assertions.*;

/** Acceptance tests for the module10 practice exercises. */
class PracticeTest {

    private static void concurrently(int threads, Runnable body) throws InterruptedException {
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        for (int i = 0; i < threads; i++) pool.submit(() -> { start.await(); body.run(); return null; });
        start.countDown();
        pool.shutdown();
        assertTrue(pool.awaitTermination(30, TimeUnit.SECONDS));
    }

    @Test
    void exercise1_staleWriterIsRejected() {
        var cfg = new Exercise1VersionedConfig(Map.of("card.daily", 50_000L));
        var v1 = cfg.read();
        assertTrue(cfg.update(v1.version(), Map.of("card.daily", 60_000L)).isPresent(), "first writer wins");
        assertTrue(cfg.update(v1.version(), Map.of("card.daily", 1L)).isEmpty(), "second writer based on v1 is rejected");
        assertEquals(60_000L, cfg.read().limitsMinor().get("card.daily"));
        assertEquals(2, cfg.read().version());
        assertThrows(IllegalArgumentException.class, () -> cfg.update(2, Map.of("x", -1L)));
        assertThrows(UnsupportedOperationException.class, () -> cfg.read().limitsMinor().put("y", 1L));
    }

    @Test
    void exercise1_concurrentWritersExactlyOneWinsPerVersion() throws Exception {
        var cfg = new Exercise1VersionedConfig(Map.of("limit", 0L));
        AtomicInteger wins = new AtomicInteger();
        concurrently(16, () -> {
            for (int i = 0; i < 1_000; i++) {
                var snap = cfg.read();
                if (cfg.update(snap.version(), Map.of("limit", snap.limitsMinor().get("limit") + 1)).isPresent()) wins.incrementAndGet();
            }
        });
        var finalSnap = cfg.read();
        assertEquals(wins.get(), finalSnap.limitsMinor().get("limit"), "no lost updates: every win increments exactly once");
        assertEquals(wins.get() + 1, finalSnap.version());
    }

    @Test
    void exercise2_stripedCounterIsExactAfterWritersFinish() throws Exception {
        var striped = new Exercise2StripedCounter(16);
        var adder = new LongAdder();
        concurrently(16, () -> {
            for (int i = 0; i < 50_000; i++) {
                striped.increment();
                adder.increment();
            }
        });
        assertEquals(800_000, striped.sum());
        assertEquals(adder.sum(), striped.sum());
        assertThrows(IllegalArgumentException.class, () -> new Exercise2StripedCounter(3));
    }
}
