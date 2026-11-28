package module11.p07_practice;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/** Acceptance tests for the module11 practice exercises. */
class PracticeTest {

    @Test
    void exercise1_refreshOnlyWhenStale() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2024-03-01T10:00:00Z"));
        AtomicInteger providerCalls = new AtomicInteger();
        var table = new Exercise1RateTable(() -> Map.of("EURUSD", BigDecimal.valueOf(1.08 + providerCalls.incrementAndGet() / 100.0)),
                now::get, Duration.ofSeconds(30));
        assertEquals(new BigDecimal("1.09"), table.rate("EURUSD"));
        now.set(now.get().plusSeconds(29));
        assertEquals(new BigDecimal("1.09"), table.rate("EURUSD"), "fresh: no refresh");
        now.set(now.get().plusSeconds(1));
        assertEquals(new BigDecimal("1.1"), table.rate("EURUSD"), "stale at exactly TTL");
        assertEquals(2, table.refreshCount());
        assertThrows(IllegalArgumentException.class, () -> table.rate("GBPJPY"));
    }

    @Test
    void exercise1_manyReadersOneRefresh() throws Exception {
        CountDownLatch slowProvider = new CountDownLatch(1);
        var table = new Exercise1RateTable(() -> {
            try {
                slowProvider.await(5, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return Map.of("EURUSD", new BigDecimal("1.0850"));
        }, () -> Instant.EPOCH.plusSeconds(1), Duration.ofHours(1));
        ExecutorService pool = Executors.newFixedThreadPool(16);
        CountDownLatch done = new CountDownLatch(64);
        for (int i = 0; i < 64; i++) pool.submit(() -> { assertEquals(new BigDecimal("1.0850"), table.rate("EURUSD")); done.countDown(); });
        Thread.sleep(50); // let readers pile up behind the refreshing writer (observation only)
        slowProvider.countDown();
        assertTrue(done.await(10, TimeUnit.SECONDS));
        pool.shutdown();
        assertEquals(1, table.refreshCount(), "the re-check under the write lock prevents 64 refreshes");
    }

    @Test
    void exercise2_rejectedPaymentsAreRecordedNotLost() throws Exception {
        CountDownLatch block = new CountDownLatch(1);
        AtomicInteger executed = new AtomicInteger();
        try (var exec = new Exercise2BoundedPaymentExecutor(2, 3)) {
            for (int i = 1; i <= 10; i++) {
                exec.submit("PAY-" + i, () -> {
                    try {
                        block.await();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                    executed.incrementAndGet();
                });
            }
            // 2 running + 3 queued; 5 rejected and recorded
            assertEquals(List.of("PAY-6", "PAY-7", "PAY-8", "PAY-9", "PAY-10"), exec.rejectedPaymentIds());
            block.countDown();
            assertEquals(List.of(), exec.shutdownGracefully(5_000));
            assertEquals(5, executed.get());
        }
    }

    @Test
    void exercise2_shutdownReturnsTasksThatNeverStartedAndThreadsAreNamed() throws Exception {
        CountDownLatch block = new CountDownLatch(1);
        Set<String> threadNames = java.util.Collections.synchronizedSet(new HashSet<>());
        var exec = new Exercise2BoundedPaymentExecutor(1, 5);
        exec.submit("P1", () -> {
            threadNames.add(Thread.currentThread().getName());
            try {
                block.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        exec.submit("P2", () -> { });
        exec.submit("P3", () -> { });
        List<String> notStarted = exec.shutdownGracefully(50);
        assertEquals(List.of("P2", "P3"), notStarted);
        assertTrue(threadNames.stream().allMatch(n -> n.startsWith("payment-worker-")));
        block.countDown();
    }
}
