package module04.p11_misconceptions;

import module04.p11_misconceptions.M01CheckThenAct.Payment;
import module04.p11_misconceptions.M07UnboundedQueues.Admission;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Each BAD test forces the race deterministically (حتمي: النتيجة والترتيب نفسهما في كل تشغيل): both threads wait on a 2-party barrier at the exact point
 * between "check" and "act", so the interleaving that breaks production happens on every run.
 */
class MisconceptionsTest {

    /**
     * Runs two tasks concurrently and waits for both (fails the test after 5 s instead of hanging).
     */
    private static void inParallel(Runnable a, Runnable b) throws Exception {
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            var fa = CompletableFuture.runAsync(a, pool);
            var fb = CompletableFuture.runAsync(b, pool);
            CompletableFuture.allOf(fa, fb).get(5, TimeUnit.SECONDS);
        }
    }

    /**
     * A hook that makes both threads meet at the same point.
     */
    private static Runnable meet(CyclicBarrier barrier) {
        return () -> {
            try {
                barrier.await(5, TimeUnit.SECONDS);
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        };
    }

    private static final Runnable NONE = () -> {
    };

    @Nested
    class M01 {
        @Test
        void bad_bothThreadsPassTheCheck_andOnePaymentIsOverwritten() throws Exception {
            var registry = new M01CheckThenAct.BadPaymentRegistry();
            var barrier = new CyclicBarrier(2);
            AtomicInteger accepted = new AtomicInteger();
            inParallel(
                    () -> {
                        if (registry.register(new Payment("P1", new BigDecimal("10")), meet(barrier)))
                            accepted.incrementAndGet();
                    },
                    () -> {
                        if (registry.register(new Payment("P1", new BigDecimal("99")), meet(barrier)))
                            accepted.incrementAndGet();
                    });
            assertEquals(2, accepted.get(), "the same payment id was accepted twice");
        }

        @Test
        void good_exactlyOneWinner() throws Exception {
            var registry = new M01CheckThenAct.GoodPaymentRegistry();
            var barrier = new CyclicBarrier(2);
            AtomicInteger accepted = new AtomicInteger();
            inParallel(
                    () -> {
                        if (registry.register(new Payment("P1", new BigDecimal("10")), meet(barrier)))
                            accepted.incrementAndGet();
                    },
                    () -> {
                        if (registry.register(new Payment("P1", new BigDecimal("99")), meet(barrier)))
                            accepted.incrementAndGet();
                    });
            assertEquals(1, accepted.get());
            assertNotNull(registry.get("P1"));
        }
    }

    @Nested
    class M02 {
        private final Function<String, BigDecimal> source = pair -> new BigDecimal("2");

        @Test
        void bad_reentrantComputeIfAbsent_failsWhenKeysShareABin() {
            // "Aa" and "BB" have the same hashCode, so they always land in the same bin.
            assertEquals("Aa".hashCode(), "BB".hashCode());
            var cache = new M02ComputeIfAbsentReentrancy.BadRateCache(Map.of("Aa", List.of("BB")), source);
            IllegalStateException e = assertThrows(IllegalStateException.class, () -> cache.rate("Aa"));
            assertTrue(e.getMessage().contains("Recursive update"));
        }

        @Test
        void bad_sameCodeWorksWhenKeysHappenToBeInDifferentBins() {
            var cache = new M02ComputeIfAbsentReentrancy.BadRateCache(
                    Map.of("EURGBP", List.of("EURUSD", "USDGBP")), source);
            assertEquals(new BigDecimal("4.0000000000"), cache.rate("EURGBP"),
                    "passes here only by luck of hashing: this is why it ships to production");
        }

        @Test
        void good_resolvesDependenciesOutsideTheLock() {
            var cache = new M02ComputeIfAbsentReentrancy.GoodRateCache(Map.of("Aa", List.of("BB")), source);
            assertEquals(new BigDecimal("2.0000000000"), cache.rate("Aa"));
            assertEquals(new BigDecimal("2"), cache.rate("BB"));
        }

        @Test
        void slowLoaderBlocksADifferentKeyInTheSameBin() throws Exception {
            Map<String, String> map = new ConcurrentHashMap<>();
            CountDownLatch insideLoader = new CountDownLatch(1);
            CountDownLatch release = new CountDownLatch(1);
            try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
                pool.submit(() -> map.computeIfAbsent("Aa", k -> {
                    insideLoader.countDown();
                    await(release);                    // a slow HTTP/DB call
                    return "slow";
                }));
                assertTrue(insideLoader.await(5, TimeUnit.SECONDS));
                var other = CompletableFuture.supplyAsync(() -> map.computeIfAbsent("BB", k -> "fast"), pool);
                assertThrows(TimeoutException.class, () -> other.get(200, TimeUnit.MILLISECONDS),
                        "a DIFFERENT key waits because it shares the bin lock");
                release.countDown();
                assertEquals("fast", other.get(5, TimeUnit.SECONDS));
            }
        }

        private void await(CountDownLatch latch) {
            try {
                latch.await(5, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    @Nested
    class M03 {
        @Test
        void bad_sizeCheckLetsBothOrdersIn() throws Exception {
            var orders = new M03SizeAsLimit.BadOpenOrders(1);
            var barrier = new CyclicBarrier(2);
            inParallel(() -> orders.place("O1", meet(barrier)), () -> orders.place("O2", meet(barrier)));
            assertEquals(2, orders.open(), "limit 1, but 2 open orders");
        }

        @Test
        void good_reservationEnforcesTheLimit() throws Exception {
            var orders = new M03SizeAsLimit.GoodOpenOrders(1);
            AtomicInteger accepted = new AtomicInteger();
            inParallel(() -> {
                        if (orders.place("O1", NONE)) accepted.incrementAndGet();
                    },
                    () -> {
                        if (orders.place("O2", NONE)) accepted.incrementAndGet();
                    });
            assertEquals(1, accepted.get());
            assertEquals(1, orders.open());
        }

        @Test
        void good_underStress_neverExceedsLimit_andReleasesSlots() throws Exception {
            var orders = new M03SizeAsLimit.GoodOpenOrders(5);
            AtomicInteger accepted = new AtomicInteger();
            try (ExecutorService pool = Executors.newFixedThreadPool(16)) {
                for (int i = 0; i < 1_000; i++) {
                    String id = "O" + i;
                    pool.submit(() -> {
                        if (orders.place(id, NONE)) accepted.incrementAndGet();
                    });
                }
            }
            assertEquals(5, accepted.get());
            assertFalse(orders.place("O-dup", NONE), "full");
            orders.close("O0");
            orders.close("O1");
            assertTrue(orders.place("O-new", NONE), "a closed order frees its slot");
        }
    }

    @Nested
    class M04 {
        private final Map<String, Long> opening = Map.of("A", 1_000L, "B", 1_000L);

        @Test
        void bad_transferDuringTheWalk_reportsMoneyThatNeverExisted() {
            var sheet = new M04WeaklyConsistentIteration.BadBalanceSheet(opening);
            List<String> moved = new ArrayList<>();

            long total = sheet.total(readKey -> {
                if (moved.isEmpty()) {                 // after reading the first account...
                    String other = readKey.equals("A") ? "B" : "A";
                    sheet.transfer(readKey, other, 100); // ...move money to the one not read yet
                    moved.add(readKey);
                }
            });

            assertEquals(List.of("A"), moved);
            assertEquals(2_100L, total, "100 counted twice: the real total is always 2,000");
        }

        @Test
        void good_readerSeesOneWholeVersion() {
            var sheet = new M04WeaklyConsistentIteration.GoodBalanceSheet(opening);
            List<String> moved = new ArrayList<>();
            long total = sheet.total(readKey -> {
                if (moved.isEmpty()) {
                    sheet.transfer(readKey, readKey.equals("A") ? "B" : "A", 100);
                    moved.add(readKey);
                }
            });
            assertEquals(2_000L, total);
            assertEquals(2_000L, sheet.total(k -> {
            }), "and the transfer is visible to the next reader");
        }

        @Test
        void good_totalIsInvariantUnderConcurrentTransfers() throws Exception {
            var sheet = new M04WeaklyConsistentIteration.GoodBalanceSheet(
                    Map.of("A", 1_000L, "B", 1_000L, "C", 1_000L, "D", 1_000L));
            String[] keys = {"A", "B", "C", "D"};
            AtomicInteger wrongTotals = new AtomicInteger();
            try (ExecutorService pool = Executors.newFixedThreadPool(8)) {
                for (int t = 0; t < 4; t++) {
                    int seed = t;
                    pool.submit(() -> {
                        for (int i = 0; i < 2_000; i++) {
                            sheet.transfer(keys[(i + seed) % 4], keys[(i + seed + 1) % 4], 7);
                        }
                    });
                }
                for (int r = 0; r < 4; r++) {
                    pool.submit(() -> {
                        for (int i = 0; i < 2_000; i++) {
                            if (sheet.total(k -> {
                            }) != 4_000L) {
                                wrongTotals.incrementAndGet();
                            }
                        }
                    });
                }
            }
            assertEquals(0, wrongTotals.get());
        }
    }

    @Nested
    class M05 {
        @Test
        void bad_nullMeansPending_worksOnHashMap_throwsOnConcurrentHashMap() {
            var onHashMap = new M05NullSemantics.BadKycStore(false);
            onHashMap.markPending("C1");
            assertTrue(onHashMap.isKnown("C1"));
            var onChm = new M05NullSemantics.BadKycStore(true);
            assertThrows(NullPointerException.class, () -> onChm.markPending("C1"));
        }

        @Test
        void good_explicitState() {
            var store = new M05NullSemantics.GoodKycStore();
            store.markPending("C1");
            assertEquals(M05NullSemantics.KycStatus.PENDING, store.status("C1").orElseThrow());
        }

        @Test
        void bad_remappingToNull_deletesAFullyRefundedAccount() {
            var balances = new M05NullSemantics.BadBalances();
            balances.open("ACC-1", 500);
            balances.post("ACC-1", -500);              // full refund (استرداد المبلغ للعميل): balance 0
            assertFalse(balances.exists("ACC-1"), "the account vanished");
            assertThrows(IllegalArgumentException.class, () -> balances.post("ACC-1", 100),
                    "the next deposit is rejected as 'unknown account'");
        }

        @Test
        void good_zeroIsAValidBalance() {
            var balances = new M05NullSemantics.GoodBalances();
            balances.open("ACC-1", 500);
            balances.post("ACC-1", -500);
            assertTrue(balances.exists("ACC-1"));
            balances.post("ACC-1", 100);
            assertThrows(IllegalArgumentException.class, () -> balances.post("NOPE", 1));
        }
    }

    @Nested
    class M06 {
        @Test
        void bad_containsThenAdd_storesDuplicates() throws Exception {
            var subs = new M06CopyOnWriteMisuse.BadSubscribers();
            var barrier = new CyclicBarrier(2);
            inParallel(() -> subs.subscribe("C1", meet(barrier)), () -> subs.subscribe("C1", meet(barrier)));
            assertEquals(List.of("C1", "C1"), subs.all(), "the customer is notified twice from now on");
        }

        @Test
        void good_addIfAbsent() throws Exception {
            var subs = new M06CopyOnWriteMisuse.GoodSubscribers();
            var barrier = new CyclicBarrier(2);
            inParallel(() -> subs.subscribe("C1", meet(barrier)), () -> subs.subscribe("C1", meet(barrier)));
            assertEquals(List.of("C1"), subs.all());
        }

        @Test
        void iteratorsAreSnapshots_andCannotRemove() {
            var list = new CopyOnWriteArrayList<>(List.of("a", "b"));
            Iterator<String> it = list.iterator();
            list.add("c");                             // after the iterator was created
            List<String> seen = new ArrayList<>();
            it.forEachRemaining(seen::add);
            assertEquals(List.of("a", "b"), seen, "the iterator does not see 'c'");
            Iterator<String> it2 = list.iterator();
            it2.next();
            assertThrows(UnsupportedOperationException.class, it2::remove);
        }

        @Test
        void auditTrail_isLockFreeAndCompleteUnderConcurrency() throws Exception {
            var trail = new M06CopyOnWriteMisuse.AuditTrail();
            try (ExecutorService pool = Executors.newFixedThreadPool(8)) {
                for (int t = 0; t < 8; t++) {
                    int id = t;
                    pool.submit(() -> {
                        for (int i = 0; i < 1_000; i++) {
                            trail.append("t" + id + "-" + i);
                        }
                    });
                }
            }
            assertEquals(8_000, trail.drainSnapshot().size());
        }
    }

    @Nested
    class M07 {
        @Test
        void bad_defaultQueue_neverPushesBack() {
            var intake = new M07UnboundedQueues.BadIntake();
            for (int i = 0; i < 100_000; i++) {
                assertEquals(Admission.ACCEPTED, intake.submit("P" + i)); // consumer is stalled
            }
            assertEquals(100_000, intake.queued());
            assertEquals(Integer.MAX_VALUE - 100_000, intake.remainingCapacity(), "still 'room' for 2 billion");
        }

        @Test
        void good_boundedQueue_rejectsExplicitlyWhenFull() throws Exception {
            var intake = new M07UnboundedQueues.GoodIntake(3, 10);
            for (int i = 0; i < 3; i++) {
                assertEquals(Admission.ACCEPTED, intake.submit("P" + i));
            }
            assertEquals(Admission.REJECTED_BUSY, intake.submit("P3"));
            assertEquals(1, intake.rejected());
            assertEquals("P0", intake.take());         // consumer frees a slot
            assertEquals(Admission.ACCEPTED, intake.submit("P4"));
        }
    }

    @Nested
    class M08 {
        @Test
        void bad_failureAfterTake_losesThePayment() {
            var worker = new M08TakeIsNotProcessed.BadWorker();
            worker.submit("P1");
            assertThrows(IllegalStateException.class,
                    () -> worker.processOne(id -> {
                        throw new IllegalStateException("downstream 500");
                    }));
            assertEquals(0, worker.queued(), "not in the queue");
            assertTrue(worker.done().isEmpty(), "and not processed: lost");
        }

        @Test
        void good_failureIsRetried_untilAcked() {
            AtomicLong now = new AtomicLong();
            var queue = new M08TakeIsNotProcessed.AckingWorkQueue(30_000, now::get);
            queue.submit("P1");
            AtomicInteger attempts = new AtomicInteger();
            assertFalse(queue.processOne(id -> {
                attempts.incrementAndGet();
                throw new IllegalStateException("downstream 500");
            }));
            assertEquals(1, queue.ready(), "nacked: back in the queue");
            assertTrue(queue.processOne(id -> attempts.incrementAndGet()));
            assertEquals(2, attempts.get());
            assertEquals(0, queue.ready() + queue.inFlight(), "acked: done");
        }

        @Test
        void good_crashedWorker_itemReturnsAfterVisibilityTimeout() {
            AtomicLong now = new AtomicLong(1_000);
            var queue = new M08TakeIsNotProcessed.AckingWorkQueue(30_000, now::get);
            queue.submit("P1");
            assertEquals("P1", queue.poll());          // worker takes it, then the pod is killed: no ack
            assertEquals(0, queue.requeueExpired(), "still within the visibility timeout");
            now.addAndGet(30_000);
            assertEquals(1, queue.requeueExpired());
            assertEquals("P1", queue.poll(), "redelivered: the handler must be idempotent");
        }
    }

    @Nested
    class M09 {
        @Test
        void bad_mutableValue_losesADeposit() throws Exception {
            var accounts = new M09MutableValues.BadAccounts();
            accounts.open("A", 1_000);
            var barrier = new CyclicBarrier(2);
            inParallel(() -> accounts.deposit("A", 100, meet(barrier)), () -> accounts.deposit("A", 200, meet(barrier)));
            assertNotEquals(1_300, accounts.balance("A"), "one deposit overwrote the other");
        }

        @Test
        void good_immutableValueReplacedAtomically() throws Exception {
            var accounts = new M09MutableValues.GoodAccounts();
            accounts.open("A", 1_000);
            var barrier = new CyclicBarrier(2);
            inParallel(() -> accounts.deposit("A", 100, meet(barrier)), () -> accounts.deposit("A", 200, meet(barrier)));
            assertEquals(1_300, accounts.get("A").balanceCents());
            assertEquals(2, accounts.get("A").version());
        }
    }

    @Nested
    class M10 {
        @Test
        void bad_longAdderLimit_isOverspent() throws Exception {
            var limit = new M10AdderLimits.BadDailyLimit(1_000);
            var barrier = new CyclicBarrier(2);
            inParallel(() -> limit.authorize(600, meet(barrier)), () -> limit.authorize(600, meet(barrier)));
            assertEquals(1_200, limit.spent(), "limit 1,000, spent 1,200");
        }

        @Test
        void good_casLimit_neverOverspends() throws Exception {
            var limit = new M10AdderLimits.GoodDailyLimit(1_000);
            var barrier = new CyclicBarrier(2);
            AtomicInteger approved = new AtomicInteger();
            inParallel(() -> {
                        if (limit.authorize(600, meet(barrier))) approved.incrementAndGet();
                    },
                    () -> {
                        if (limit.authorize(600, meet(barrier))) approved.incrementAndGet();
                    });
            assertEquals(1, approved.get());
            assertEquals(600, limit.spent());
        }

        @Test
        void good_underStress_exactlyAtTheLimit() throws Exception {
            var limit = new M10AdderLimits.GoodDailyLimit(10_000);
            try (ExecutorService pool = Executors.newFixedThreadPool(16)) {
                for (int i = 0; i < 5_000; i++) {
                    pool.submit(() -> limit.authorize(7, NONE));
                }
            }
            assertTrue(limit.spent() <= 10_000);
            assertTrue(limit.spent() > 10_000 - 7, "fills up to the last possible 7");
        }
    }
}
