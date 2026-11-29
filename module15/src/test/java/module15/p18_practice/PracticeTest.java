package module15.p18_practice;

import module15.p18_practice.Exercise1IdempotentRefunds.Outcome;
import module15.p18_practice.Exercise1IdempotentRefunds.Status;
import module15.p18_practice.Exercise2ExpiringHolds.CaptureResult;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/** Acceptance tests for the module15 practice exercises. */
class PracticeTest {
    private static BigDecimal d(String s) {
        return new BigDecimal(s);
    }

    @Test
    void exercise1_partialRefundsIdempotencyAndConflicts() {
        var svc = new Exercise1IdempotentRefunds();
        svc.capture("P1", d("100.00"));
        assertEquals(new Outcome(Status.REFUNDED, d("30.00")), svc.refund("P1", "r1", d("30.00")));
        assertEquals(new Outcome(Status.REFUNDED, d("30.00")), svc.refund("P1", "r1", d("30.0")), "retry: same outcome, scale-insensitive");
        assertEquals(new Outcome(Status.EXCEEDS_REFUNDABLE, d("30.00")), svc.refund("P1", "r2", d("70.01")));
        assertEquals(new Outcome(Status.REFUNDED, d("100.00")), svc.refund("P1", "r3", d("70.00")));
        assertThrows(Exercise1IdempotentRefunds.ConflictException.class, () -> svc.refund("P1", "r1", d("5")));
        assertEquals(Status.UNKNOWN_PAYMENT, svc.refund("NOPE", "r1", d("1")).status());
        assertEquals(2, svc.refundCount("P1"));
    }

    @Test
    void exercise1_concurrentRefundsNeverExceedCaptured() throws Exception {
        var svc = new Exercise1IdempotentRefunds();
        svc.capture("P1", d("100.00"));
        AtomicInteger refunded = new AtomicInteger();
        ExecutorService pool = Executors.newFixedThreadPool(16);
        CountDownLatch start = new CountDownLatch(1);
        for (int t = 0; t < 16; t++) {
            int tid = t;
            pool.submit(() -> {
                start.await();
                for (int i = 0; i < 50; i++) {
                    String key = "k" + (tid * 50 + i) % 400; // keys shared between threads: concurrent retries (إعادة المحاولة)
                    if (svc.refund("P1", key, d("1.00")).status() == Status.REFUNDED) refunded.incrementAndGet();
                }
                return null;
            });
        }
        start.countDown();
        pool.shutdown();
        assertTrue(pool.awaitTermination(20, TimeUnit.SECONDS));
        assertEquals(d("100.00"), svc.refundedTotal("P1"), "exactly the captured amount");
        assertEquals(100, svc.refundCount("P1"), "each key refunded at most once");
    }

    private final AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2024-03-01T10:00:00Z"));

    @Test
    void exercise2_captureBeforeExpiryAndSweepAfter() {
        var holds = new Exercise2ExpiringHolds(now::get, Duration.ofDays(7));
        holds.authorise("H1", "card-1", d("50.00"));
        holds.authorise("H2", "card-1", d("20.00"));
        now.set(now.get().plusSeconds(60));
        holds.authorise("H3", "card-2", d("5.00"));
        assertEquals(d("70.00"), holds.heldAmount("card-1"));
        assertEquals(CaptureResult.CAPTURED, holds.capture("H1"));
        assertEquals(d("20.00"), holds.heldAmount("card-1"));

        now.set(Instant.parse("2024-03-08T10:00:00Z")); // exactly H2's expiry
        assertEquals(List.of("H2"), holds.sweep(), "expiry inclusive; H3 expires a minute later");
        assertEquals(BigDecimal.ZERO, holds.heldAmount("card-1"), "funds released");
        assertEquals(CaptureResult.UNKNOWN_HOLD, holds.capture("H2"));
        now.set(now.get().plusSeconds(60));
        assertEquals(CaptureResult.EXPIRED, holds.capture("H3"), "too late to capture");
        assertEquals(BigDecimal.ZERO, holds.heldAmount("card-2"));
    }

    @Test
    void exercise2_validation() {
        var holds = new Exercise2ExpiringHolds(now::get, Duration.ofDays(7));
        holds.authorise("H1", "c", d("1"));
        assertThrows(IllegalStateException.class, () -> holds.authorise("H1", "c", d("1")));
        assertThrows(IllegalArgumentException.class, () -> holds.authorise("H2", "c", d("0")));
        assertTrue(holds.sweep().isEmpty());
    }
}
