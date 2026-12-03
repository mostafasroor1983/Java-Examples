package module15.p19_misconceptions;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;

class MisconceptionsTest {

    @Test
    void m01_bad_reusedKeyReturnsWrongConfirmation() {
        var s = new M01IdempotencyPayload.BadService();
        s.pay("K1", new M01IdempotencyPayload.PaymentRequest("bob", "5.00"));
        assertEquals("PAID 5.00 to bob", s.pay("K1", new M01IdempotencyPayload.PaymentRequest("eve", "500.00")));
    }

    @Test
    void m01_good_replaysSameRequest_rejectsDifferentOne() {
        var s = new M01IdempotencyPayload.GoodService();
        var req = new M01IdempotencyPayload.PaymentRequest("bob", "5.00");
        assertEquals("PAID 5.00 to bob", s.pay("K1", req));
        assertEquals("PAID 5.00 to bob", s.pay("K1", req));
        assertThrows(IllegalArgumentException.class,
                () -> s.pay("K1", new M01IdempotencyPayload.PaymentRequest("eve", "500.00")));
    }

    @Test
    void m02_bad_hotEntryEvictedFirst() {
        Map<String, String> c = M02LruAccessOrder.badCache(2);
        c.put("EURUSD", "1.08");
        c.put("GBPUSD", "1.27");
        c.get("EURUSD");                    // hot
        c.put("USDJPY", "150");
        assertFalse(c.containsKey("EURUSD"));
    }

    @Test
    void m02_good_leastRecentlyUsedEvicted() {
        Map<String, String> c = M02LruAccessOrder.goodCache(2);
        c.put("EURUSD", "1.08");
        c.put("GBPUSD", "1.27");
        c.get("EURUSD");
        c.put("USDJPY", "150");
        assertTrue(c.containsKey("EURUSD"));
        assertFalse(c.containsKey("GBPUSD"));
    }

    private static int acceptedAround(java.util.function.LongPredicate limiter) {
        int ok = 0;
        for (int i = 0; i < 10; i++) {
            if (limiter.test(999)) ok++;    // end of window 0
        }
        for (int i = 0; i < 10; i++) {
            if (limiter.test(1000)) ok++;   // start of window 1, 1 ms later
        }
        return ok;
    }

    @Test
    void m03_bad_fixedWindowAllowsDoubleAtTheBoundary() {
        var fw = new M03FixedWindowBurst.FixedWindow(10);
        assertEquals(20, acceptedAround(fw::allow));
    }

    @Test
    void m03_good_slidingLogHoldsOverAnySecond() {
        var sl = new M03FixedWindowBurst.SlidingLog(10);
        assertEquals(10, acceptedAround(sl::allow));
    }

    private static final Consumer<String> BROKER_DOWN = e -> {
        throw new IllegalStateException("broker unavailable");
    };

    @Test
    void m04_bad_paymentSavedButEventLost() {
        var db = new M04DualWrite.Database();
        assertThrows(IllegalStateException.class, () -> M04DualWrite.badCreate(db, BROKER_DOWN, "p-1"));
        assertEquals(List.of("p-1"), db.payments);
        assertTrue(db.outbox.isEmpty(), "nothing left to retry");
    }

    @Test
    void m04_good_outboxSurvivesBrokerOutage() {
        var db = new M04DualWrite.Database();
        M04DualWrite.goodCreate(db, "p-1");
        assertThrows(IllegalStateException.class, () -> M04DualWrite.relay(db, BROKER_DOWN));
        assertEquals(List.of("PaymentCreated:p-1"), db.outbox, "kept for the next relay run");
        List<String> published = new ArrayList<>();
        assertEquals(1, M04DualWrite.relay(db, published::add));
        assertEquals(List.of("PaymentCreated:p-1"), published);
    }

    @Test
    void m05_bad_everyClientRetriesInLockstep() {
        assertEquals(1, new HashSet<>(M05RetryWithoutJitter.badDelays(5)).size());
    }

    @Test
    void m05_good_delaysGrowAreCappedAndSpread() {
        Random r = new Random(42);
        List<Long> d = M05RetryWithoutJitter.goodDelays(10, 100, 5_000, r);
        assertTrue(d.stream().allMatch(x -> x >= 0 && x <= 5_000));
        assertTrue(new HashSet<>(d).size() > 5, "clients spread out");
        // two clients with different randomness retry (إعادة المحاولة) at different times
        assertNotEquals(M05RetryWithoutJitter.goodDelays(3, 100, 5_000, new Random(1)),
                M05RetryWithoutJitter.goodDelays(3, 100, 5_000, new Random(2)));
    }

    @Test
    void m06_bad_slowDepositOvertakenByWithdrawal() throws InterruptedException {
        var pool = new M06PerKeyOrdering.SharedPool();
        List<String> processed = new ArrayList<>();
        CountDownLatch withdrawalDone = new CountDownLatch(1);
        try {
            pool.submit("acc-1", M06PerKeyOrdering.event("deposit", processed, n -> {
                try {
                    withdrawalDone.await(5, TimeUnit.SECONDS);   // a slow deposit (GC pause, slow DB)
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }));
            pool.submit("acc-1", M06PerKeyOrdering.event("withdraw", processed, n -> { }));
            assertTrue(waitFor(processed, 1));
            withdrawalDone.countDown();
            assertTrue(waitFor(processed, 2));
            assertEquals(List.of("withdraw", "deposit"), processed);
        } finally {
            pool.shutdown();
        }
    }

    @Test
    void m06_good_sameAccountSameLane() throws InterruptedException {
        var lanes = new M06PerKeyOrdering.KeyedLanes(4);
        List<String> processed = new ArrayList<>();
        try {
            lanes.submit("acc-1", M06PerKeyOrdering.event("deposit", processed, n -> {
                try {
                    Thread.sleep(50);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }));
            lanes.submit("acc-1", M06PerKeyOrdering.event("withdraw", processed, n -> { }));
            assertTrue(waitFor(processed, 2));
            assertEquals(List.of("deposit", "withdraw"), processed);
        } finally {
            lanes.shutdown();
        }
    }

    private static boolean waitFor(List<String> processed, int n) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (System.nanoTime() < deadline) {
            synchronized (processed) {
                if (processed.size() >= n) {
                    return true;
                }
            }
            Thread.sleep(5);
        }
        return false;
    }
}
