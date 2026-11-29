package module09.p08_practice;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/** Acceptance tests for the module09 practice exercises. */
class PracticeTest {

    @Test
    void exercise1_neverMoreThanNInFlight() throws Exception {
        var client = new Exercise1ConcurrencyLimitedClient(5, Duration.ofSeconds(10));
        ExecutorService pool = Executors.newFixedThreadPool(20);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger ok = new AtomicInteger();
        for (int i = 0; i < 200; i++) {
            pool.submit(() -> {
                start.await();
                client.call(() -> {
                    try {
                        Thread.sleep(2); // provider latency (زمن الاستجابة)
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                    return ok.incrementAndGet();
                });
                return null;
            });
        }
        start.countDown();
        pool.shutdown();
        assertTrue(pool.awaitTermination(30, TimeUnit.SECONDS));
        assertEquals(200, ok.get());
        assertTrue(client.peakInFlight() <= 5 && client.peakInFlight() > 1, "peak " + client.peakInFlight());
        assertEquals(5, client.availablePermits(), "all permits returned");
    }

    @Test
    void exercise1_rejectsWhenBusyAndReleasesOnFailure() throws Exception {
        var client = new Exercise1ConcurrencyLimitedClient(1, Duration.ofMillis(20));
        assertThrows(IllegalStateException.class, () -> client.call(() -> { throw new IllegalStateException("PSP 500"); }));
        assertEquals(1, client.availablePermits(), "released despite the exception");
        CountDownLatch holding = new CountDownLatch(1), release = new CountDownLatch(1);
        Thread holder = new Thread(() -> {
            try {
                client.call(() -> {
                    holding.countDown();
                    try {
                        release.await();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                    return null;
                });
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        holder.start();
        assertTrue(holding.await(5, TimeUnit.SECONDS));
        assertThrows(Exercise1ConcurrencyLimitedClient.TooBusyException.class, () -> client.call(() -> "x"));
        assertEquals(1, client.rejectedCount());
        release.countDown();
        holder.join(5_000);
    }

    @Test
    void exercise2_grandTotalAfterAllRegions() throws Exception {
        var outcome = Exercise2EndOfDaySettlement.settle(List.of("EU", "UK", "US"),
                r -> switch (r) { case "EU" -> new BigDecimal("100.50"); case "UK" -> new BigDecimal("20.25"); default -> new BigDecimal("-5.75"); },
                5_000);
        assertEquals(new BigDecimal("115.00"), outcome.grandTotal());
        assertEquals(3, outcome.subtotals().size());
    }

    @Test
    void exercise2_oneFailingRegionAbortsTheSettlement() {
        var ex = assertThrows(IllegalStateException.class, () -> Exercise2EndOfDaySettlement.settle(List.of("EU", "UK", "US"), r -> {
            if (r.equals("UK")) throw new IllegalStateException("UK ledger unavailable");
            return BigDecimal.ONE;
        }, 5_000));
        assertTrue(ex.getMessage().contains("aborted"));
    }
}
