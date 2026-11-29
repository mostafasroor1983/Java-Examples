package module03.p05_usecases;

import module03.p05_usecases.ArrayDequeUseCases.TransferEdge;
import module03.p05_usecases.ArrayListUseCases.TimedTransaction;
import module03.p05_usecases.ArrayListUseCases.Transaction;
import module03.p05_usecases.HashMapUseCases.Account;
import module03.p05_usecases.HashMapUseCases.AccountCurrency;
import module03.p05_usecases.HashMapUseCases.CardPayment;
import module03.p05_usecases.HashMapUseCases.Invoice;
import module03.p05_usecases.HashMapUseCases.Posting;
import module03.p05_usecases.HashSetUseCases.Transfer;
import module03.p05_usecases.PriorityQueueUseCases.FeedEvent;
import module03.p05_usecases.PriorityQueueUseCases.PaymentJob;
import module03.p05_usecases.PriorityQueueUseCases.Urgency;
import module03.p05_usecases.TreeMapUseCases.Fill;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class CollectionUseCasesTest {

    private static BigDecimal bd(String v) {
        return new BigDecimal(v);
    }

    @Nested
    class ArrayListTests {
        private final List<Transaction> statement = List.of(
                new Transaction("t1", bd("10"), false), new Transaction("t2", bd("20"), true),
                new Transaction("t3", bd("30"), false), new Transaction("t4", bd("40"), false),
                new Transaction("t5", bd("50"), false));

        @Test
        void statementPaging() {
            assertEquals(List.of("t1", "t2"), ids(ArrayListUseCases.statementPage(statement, 0, 2)));
            assertEquals(List.of("t5"), ids(ArrayListUseCases.statementPage(statement, 2, 2)), "last page is short");
            assertTrue(ArrayListUseCases.statementPage(statement, 3, 2).isEmpty(), "past the end");
            assertThrows(IllegalArgumentException.class, () -> ArrayListUseCases.statementPage(statement, 0, 0));
        }

        @Test
        void settledTotalSkipsDeclinedAndLeavesInputUntouched() {
            List<Transaction> input = new ArrayList<>(statement);
            assertEquals(bd("130"), ArrayListUseCases.settledTotal(input));
            assertEquals(5, input.size());
        }

        @Test
        void advanced_binarySearchFindsFirstAtOrAfter() {
            List<TimedTransaction> sorted = List.of(new TimedTransaction("a", 100), new TimedTransaction("b", 200),
                    new TimedTransaction("c", 200), new TimedTransaction("d", 200), new TimedTransaction("e", 300));
            assertEquals(List.of("b", "c", "d", "e"), timedIds(ArrayListUseCases.since(sorted, 200)),
                    "exact hit with duplicates starts at the first duplicate");
            assertEquals(List.of("e"), timedIds(ArrayListUseCases.since(sorted, 250)), "between keys: insertion point");
            assertEquals(5, ArrayListUseCases.since(sorted, 0).size(), "before everything");
            assertTrue(ArrayListUseCases.since(sorted, 301).isEmpty(), "after everything");
        }

        @Test
        void advanced_mergeTwoSortedFeeds() {
            var a = List.of(new TimedTransaction("a1", 1), new TimedTransaction("a2", 5), new TimedTransaction("a3", 9));
            var b = List.of(new TimedTransaction("b1", 2), new TimedTransaction("b2", 5));
            assertEquals(List.of("a1", "b1", "a2", "b2", "a3"), timedIds(ArrayListUseCases.mergeSorted(a, b)),
                    "ties keep feed A first");
            assertEquals(List.of("b1", "b2"), timedIds(ArrayListUseCases.mergeSorted(List.of(), b)));
        }

        private List<String> ids(List<Transaction> ts) {
            return ts.stream().map(Transaction::id).toList();
        }

        private List<String> timedIds(List<TimedTransaction> ts) {
            return ts.stream().map(TimedTransaction::id).toList();
        }
    }

    @Nested
    class ArrayDequeTests {
        @Test
        void fifoProcessingWithOneRetry() {
            List<String> attempts = new ArrayList<>();
            List<String> failed = new ArrayList<>();
            // "r2" fails the first time only; "r3" always fails
            List<String> done = ArrayDequeUseCases.processInArrivalOrder(List.of("r1", "r2", "r3", "r4"), r -> {
                attempts.add(r);
                return r.equals("r2") ? attempts.stream().filter("r2"::equals).count() > 1 : !r.equals("r3");
            }, failed);
            assertEquals(List.of("r1", "r4", "r2"), done, "retried request goes to the back of the queue");
            assertEquals(List.of("r3"), failed);
        }

        @Test
        void undoIsLastInFirstOut() {
            ArrayDequeUseCases.CartHistory history = new ArrayDequeUseCases.CartHistory();
            history.perform("add shoes");
            history.perform("add hat");
            history.perform("apply coupon");
            assertEquals("apply coupon", history.undo());
            assertEquals("add hat", history.undo());
            assertEquals(1, history.size());
            history.undo();
            assertNull(history.undo(), "nothing left to undo");
        }

        @Test
        void advanced_slidingWindowMaximum() {
            long[] prices = {101, 99, 105, 103, 102, 98, 110};
            assertArrayEquals(new long[]{105, 105, 105, 103, 110}, ArrayDequeUseCases.slidingMax(prices, 3));
            assertArrayEquals(prices, ArrayDequeUseCases.slidingMax(prices, 1), "window of 1 = the prices");
            assertArrayEquals(new long[]{110}, ArrayDequeUseCases.slidingMax(prices, prices.length));
            assertArrayEquals(new long[]{5, 5, 5}, ArrayDequeUseCases.slidingMax(new long[]{5, 5, 5, 5}, 2), "equal prices");
            assertThrows(IllegalArgumentException.class, () -> ArrayDequeUseCases.slidingMax(prices, 0));
        }

        @Test
        void advanced_fundTracingWithinHops() {
            var transfers = List.of(new TransferEdge("A", "B"), new TransferEdge("B", "C"), new TransferEdge("C", "D"),
                    new TransferEdge("C", "A"), new TransferEdge("X", "A"), new TransferEdge("B", "E"));
            assertEquals(Set.of("B"), ArrayDequeUseCases.reachableWithin(transfers, "A", 1));
            assertEquals(Set.of("B", "C", "E"), ArrayDequeUseCases.reachableWithin(transfers, "A", 2));
            assertEquals(Set.of("B", "C", "D", "E"), ArrayDequeUseCases.reachableWithin(transfers, "A", 10),
                    "the C -> A cycle terminates and the source is excluded; X is upstream, not reachable");
            assertTrue(ArrayDequeUseCases.reachableWithin(transfers, "D", 5).isEmpty());
        }


        @Test
        void advanced_fundTracingWithinHops2() {
            var transfers = List.of(new TransferEdge("A", "B"), new TransferEdge("B", "C"), new TransferEdge("C", "D"),
                    new TransferEdge("C", "A"), new TransferEdge("X", "A"), new TransferEdge("B", "E"));
            assertEquals(Set.of("B"), ArrayDequeUseCases.reachableWithin2(transfers, "A", 1));
            assertEquals(Set.of("B", "C", "E"), ArrayDequeUseCases.reachableWithin2(transfers, "A", 2));
            assertEquals(Set.of("B", "C", "D", "E"), ArrayDequeUseCases.reachableWithin2(transfers, "A", 10),
                    "the C -> A cycle terminates and the source is excluded; X is upstream, not reachable");
            assertTrue(ArrayDequeUseCases.reachableWithin2(transfers, "D", 5).isEmpty());
        }
    }

    @Nested
    class PriorityQueueTests {
        @Test
        void urgentFirstThenOldestFirst() {
            List<String> order = PriorityQueueUseCases.processingOrder(List.of(
                    new PaymentJob("low-1", Urgency.LOW, 1),
                    new PaymentJob("normal-5", Urgency.NORMAL, 5),
                    new PaymentJob("urgent-9", Urgency.URGENT, 9),
                    new PaymentJob("normal-2", Urgency.NORMAL, 2),
                    new PaymentJob("urgent-3", Urgency.URGENT, 3)));
            assertEquals(List.of("urgent-3", "urgent-9", "normal-2", "normal-5", "low-1"), order);
        }

        @Test
        void topKLargestTransactions() {
            var ts = List.of(
                    new PriorityQueueUseCases.Transaction("a", bd("5")),
                    new PriorityQueueUseCases.Transaction("b", bd("900")),
                    new PriorityQueueUseCases.Transaction("c", bd("42")),
                    new PriorityQueueUseCases.Transaction("d", bd("1000")),
                    new PriorityQueueUseCases.Transaction("e", bd("7")));
            assertEquals(List.of("d", "b", "c"),
                    PriorityQueueUseCases.largest(ts, 3).stream().map(PriorityQueueUseCases.Transaction::id).toList());
            assertEquals(5, PriorityQueueUseCases.largest(ts, 10).size(), "k larger than input returns everything");
            assertTrue(PriorityQueueUseCases.largest(ts, 0).isEmpty());
        }

        @Test
        void advanced_kWayMergeOfRegionalFeeds() {
            var eu = List.of(new FeedEvent("eu1", 1),
                    new FeedEvent("eu2", 6));
            var us = List.of(new FeedEvent("us1", 2),
                    new FeedEvent("us2", 3),
                    new FeedEvent("us3", 9));

            var apac = List.of(new FeedEvent("ap1", 6));

            List<String> merged = PriorityQueueUseCases.mergeFeeds(List.of(eu, us, List.of(), apac)).stream()
                    .map(FeedEvent::id).toList();

            assertEquals(List.of("eu1", "us1", "us2", "eu2", "ap1", "us3"), merged, "ties broken by feed order");
            assertTrue(PriorityQueueUseCases.mergeFeeds(List.of()).isEmpty());
        }

        @Test
        void advanced_runningMedian() {
            var median = new PriorityQueueUseCases.RunningMedian();
            assertThrows(IllegalStateException.class, median::medianCents);
            long[] amounts = {500, 100, 900, 300, 700, 200};
            long[] expected = {500, 300, 500, 400, 500, 400}; // median after each payment
            for (int i = 0; i < amounts.length; i++) {
                median.add(amounts[i]);
                assertEquals(expected[i], median.medianCents(), "after " + (i + 1) + " payments");
            }
        }
    }

    @Nested
    class HashMapTests {
        @Test
        void accountLookupById() {
            var dir = new HashMapUseCases.AccountDirectory(List.of(
                    new Account("ACC-1", "Ana", bd("100")), new Account("ACC-2", "Ben", bd("5"))));
            assertEquals("Ben", dir.find("ACC-2").map(Account::owner).orElseThrow());
            assertEquals(Optional.empty(), dir.find("ACC-404"));
            assertThrows(IllegalArgumentException.class, () -> new HashMapUseCases.AccountDirectory(List.of(
                    new Account("ACC-1", "Ana", bd("1")), new Account("ACC-1", "Eve", bd("2")))));
        }

        @Test
        void spendPerMerchant() {
            Map<String, BigDecimal> totals = HashMapUseCases.spendPerMerchant(List.of(
                    new CardPayment("Coffee", bd("3.50")), new CardPayment("Books", bd("20.00")),
                    new CardPayment("Coffee", bd("4.25"))));
            assertEquals(Map.of("Coffee", bd("7.75"), "Books", bd("20.00")), totals);
        }

        @Test
        void advanced_twoInvoicesMatchAPayment() {
            var invoices = List.of(new Invoice("I1", 12_000), new Invoice("I2", 4_550),
                    new Invoice("I3", 7_450), new Invoice("I4", 5_000));
            assertEquals(List.of("I2", "I3"), HashMapUseCases.matchTwoInvoices(invoices, 12_000).orElseThrow()
                    .stream().map(Invoice::id).toList());
            assertEquals(Optional.empty(), HashMapUseCases.matchTwoInvoices(invoices, 10_000),
                    "one invoice cannot be used twice (5000 + 5000)");
            var twins = List.of(new Invoice("A", 5_000), new Invoice("B", 5_000));
            assertEquals(List.of("A", "B"), HashMapUseCases.matchTwoInvoices(twins, 10_000).orElseThrow()
                    .stream().map(Invoice::id).toList(), "two different invoices with equal amounts do match");
        }

        @Test
        void advanced_multimapWithCompositeRecordKey() {
            var groups = HashMapUseCases.groupByAccountAndCurrency(List.of(
                    new Posting("ACC-1", "EUR", 100), new Posting("ACC-1", "USD", 50),
                    new Posting("ACC-1", "EUR", -30), new Posting("ACC-2", "EUR", 70)));
            assertEquals(3, groups.size());
            assertEquals(List.of(100L, -30L), groups.get(new AccountCurrency("ACC-1", "EUR")).stream()
                    .map(Posting::amountCents).toList(), "a NEW but equal record finds the group");
            assertNull(groups.get(new AccountCurrency("ACC-2", "USD")));
        }
    }

    @Nested
    class TreeMapTests {
        @Test
        void feeTierByFloorEntry() {
            var fees = new TreeMapUseCases.FeeSchedule()
                    .tier(bd("0"), bd("1.00"))
                    .tier(bd("100"), bd("2.50"))
                    .tier(bd("1000"), bd("5.00"));

            assertEquals(bd("1.00"), fees.feeFor(bd("99.99")));
            assertEquals(bd("2.50"), fees.feeFor(bd("100")), "bracket lower bound is inclusive");
            assertEquals(bd("5.00"), fees.feeFor(bd("250000")));
            assertThrows(IllegalArgumentException.class, () -> fees.feeFor(bd("-1")));
        }

        @Test
        void totalForDateRange() {
            var daily = new TreeMap<LocalDate, BigDecimal>(Map.of(
                    LocalDate.of(2026, 1, 1), bd("10"),
                    LocalDate.of(2026, 1, 2), bd("20"),
                    LocalDate.of(2026, 1, 5), bd("50"),
                    LocalDate.of(2026, 2, 1), bd("999")));
            assertEquals(bd("80"), TreeMapUseCases.totalBetween(daily, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31)));
            assertEquals(bd("20"), TreeMapUseCases.totalBetween(daily, LocalDate.of(2026, 1, 2), LocalDate.of(2026, 1, 4)));
        }

        @Test
        void advanced_orderBookMarketBuyWalksCheapestAsks() {
            var book = new TreeMapUseCases.OrderBook();
            book.addAsk(10_100, 5);
            book.addAsk(10_050, 3);
            book.addAsk(10_050, 2);                    // same level aggregates to 5
            book.addAsk(10_200, 10);
            book.addBid(9_900, 4);
            book.addBid(10_000, 1);
            assertEquals(10_050L, book.bestAsk());
            assertEquals(10_000L, book.bestBid(), "highest bid first");

            assertEquals(List.of(new Fill(10_050, 5),
                    new Fill(10_100, 2)), book.marketBuy(7));
            assertEquals(10_100L, book.bestAsk(), "partially consumed level stays with 3 left");
            assertEquals(List.of(new Fill(10_100, 3),
                    new Fill(10_200, 10)), book.marketBuy(100), "book runs dry");
            assertNull(book.bestAsk());
        }

        @Test
        void advanced_intervalOverlapCheck() {
            var calendar = new TreeMapUseCases.MaintenanceCalendar();
            assertTrue(calendar.book(100, 200));
            assertTrue(calendar.book(300, 400));
            assertFalse(calendar.book(150, 250), "overlaps the end of [100,200)");
            assertFalse(calendar.book(250, 350), "overlaps the start of [300,400)");
            assertFalse(calendar.book(50, 500), "contains both");
            assertFalse(calendar.book(120, 180), "inside an existing window");
            assertTrue(calendar.book(200, 300), "touching ends do not overlap (end is exclusive)");
            assertEquals(3, calendar.size());
            assertThrows(IllegalArgumentException.class, () -> calendar.book(10, 10));
        }
    }

    @Nested
    class LinkedHashMapTests {
        @Test
        void lruEvictsLeastRecentlyUsed() {
            var cache = new LinkedHashMapUseCases.LruCache<String, BigDecimal>(2);
            cache.put("EURUSD", bd("1.08"));
            cache.put("GBPUSD", bd("1.27"));
            cache.get("EURUSD");                       // EURUSD is now the most recently used
            cache.put("USDJPY", bd("151.2"));          // evicts GBPUSD
            assertEquals(Set.of("EURUSD", "USDJPY"), cache.keySet());
            assertEquals(List.of("EURUSD", "USDJPY"), List.copyOf(cache.keySet()), "iteration = LRU to MRU");
        }

        @Test
        void basketKeepsFirstAddedOrder() {
            var basket = LinkedHashMapUseCases.basket(List.of("milk", "bread", "milk", "eggs", "bread", "milk"));
            assertEquals(List.of("milk", "bread", "eggs"), List.copyOf(basket.keySet()));
            assertEquals(List.of(3, 2, 1), List.copyOf(basket.values()));
            assertEquals(Map.of("milk", 3, "bread", 2, "eggs", 1), basket);
        }

        @Test
        void advanced_idempotencyKeysExpireFromTheHead() {
            AtomicLong now = new AtomicLong(0);
            var store = new LinkedHashMapUseCases.ExpiringKeyStore(1_000, now::get);
            assertTrue(store.firstTime("k1"));
            now.set(400);
            assertTrue(store.firstTime("k2"));
            assertFalse(store.firstTime("k1"), "duplicate within the TTL");
            now.set(1_000);
            assertTrue(store.firstTime("k1"), "k1 expired at exactly TTL and is new again");
            assertFalse(store.firstTime("k2"), "k2 (seen at 400) is still live");
            now.set(5_000);
            assertTrue(store.firstTime("k3"));
            assertEquals(1, store.size(), "everything older was purged");
        }

        @Test
        void advanced_firstNonRepeatingReference() {
            assertEquals(Optional.of("R3"),
                    LinkedHashMapUseCases.firstUnique(List.of("R1", "R2", "R1", "R3", "R2", "R4")));
            assertEquals(Optional.empty(), LinkedHashMapUseCases.firstUnique(List.of("R1", "R1")));
        }

        @Test
        void advanced_firstUniqueIndex() {
            assertEquals(1, LinkedHashMapUseCases.firstUniqueIndex("SWISS"));
            assertEquals(5, LinkedHashMapUseCases.firstUniqueIndex("DLBBLMD"));
            assertEquals(-1, LinkedHashMapUseCases.firstUniqueIndex("LKFFKL"));
            assertThrows(IllegalArgumentException.class, () -> LinkedHashMapUseCases.firstUniqueIndex(null));
        }

    }

    @Nested
    class HashSetTests {
        @Test
        void processEachEventOnce() {
            assertEquals(List.of("e1", "e2", "e3"),
                    HashSetUseCases.processOnce(List.of("e1", "e2", "e1", "e3", "e2")));
        }

        @Test
        void blockedDestinationCountries() {
            var blocked = HashSetUseCases.blocked(List.of(new Transfer("t1", "DE"),
                    new Transfer("t2", "KP"), new Transfer("t3", "IR")), Set.of("KP", "IR"));
            assertEquals(List.of("t2", "t3"), blocked.stream().map(Transfer::id).toList());
        }

        @Test
        void advanced_reconciliationWithSetAlgebra() {
            List<String> ledger = new ArrayList<>(List.of("P1", "P2", "P3", "P4"));
            List<String> bank = List.of("P2", "P4", "P5");
            var r = HashSetUseCases.reconcile(ledger, bank);
            assertEquals(Set.of("P2", "P4"), r.matched());
            assertEquals(Set.of("P1", "P3"), r.missingAtBank());
            assertEquals(Set.of("P5"), r.missingInLedger());
            assertEquals(4, ledger.size(), "inputs untouched");
        }

        @Test
        void advanced_longestStreakOfConsecutiveDays() {
            LocalDate d = LocalDate.of(2026, 2, 26);
            var days = List.of(d, d.plusDays(1), d.plusDays(2), d.plusDays(3), // crosses into March: 4 days
                    d.plusDays(10), d.plusDays(11), d.plusDays(1));            // a 2-day run and a duplicate
            assertEquals(4, HashSetUseCases.longestStreak(days));
            assertEquals(0, HashSetUseCases.longestStreak(List.of()));
        }
    }

    @Nested
    class TreeSetTests {
        @Test
        void distinctSortedCurrencies() {
            assertEquals(List.of("EUR", "GBP", "USD"),
                    TreeSetUseCases.distinctSortedCurrencies(List.of("USD", "EUR", "USD", "GBP", "EUR")));
        }

        @Test
        void nextSettlementDateOnOrAfter() {
            var dates = List.of(LocalDate.of(2026, 3, 2),
                    LocalDate.of(2026, 3, 4),
                    LocalDate.of(2026, 3, 9));
            assertEquals(Optional.of(LocalDate.of(2026, 3, 4)),
                    TreeSetUseCases.nextSettlementDate(dates, LocalDate.of(2026, 3, 3)));
            assertEquals(Optional.of(LocalDate.of(2026, 3, 4)),
                    TreeSetUseCases.nextSettlementDate(dates, LocalDate.of(2026, 3, 4)), "same day counts");
            assertEquals(Optional.empty(), TreeSetUseCases.nextSettlementDate(dates, LocalDate.of(2026, 3, 10)));
        }

        @Test
        void advanced_nearDuplicateCardPayments() {
            var payments = List.of(
                    new TreeSetUseCases.CardPayment("p1", "card-A", 4_999, 10_000),
                    new TreeSetUseCases.CardPayment("p2", "card-B", 4_999, 10_500), // other card
                    new TreeSetUseCases.CardPayment("p3", "card-A", 4_999, 70_000), // same card+amount, 60 s later
                    new TreeSetUseCases.CardPayment("p4", "card-A", 1_000, 10_100), // other amount
                    new TreeSetUseCases.CardPayment("p5", "card-A", 4_999, 9_000),  // arrives late, 1 s before p1
                    new TreeSetUseCases.CardPayment("p6", "card-C", 700, 1_000),
                    new TreeSetUseCases.CardPayment("p7", "card-C", 700, 1_000));   // exact same instant
            assertEquals(List.of("p1", "p5", "p6", "p7"), TreeSetUseCases.suspectedDuplicates(payments, 30_000));
        }

        @Test
        void advanced_leaderboardNeedsTieBreakerAndRemoveBeforeUpdate() {
            var board = new TreeSetUseCases.MerchantLeaderboard();
            board.record("Coffee", 500);
            board.record("Books", 500);                // equal volume: still two distinct entries
            board.record("Travel", 300);
            assertEquals(3, board.size());
            assertEquals(List.of("Books", "Coffee", "Travel"), board.top(3), "ties ordered by name");
            board.record("Travel", 900);               // 1200: moves to the top
            assertEquals(List.of("Travel", "Books"), board.top(2));
            assertEquals(3, board.size(), "the old Travel entry was removed, not duplicated");
        }
    }
}
