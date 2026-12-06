package module04.p13_comparators;

import module04.p13_comparators.C01ComparableNaturalOrder.AccountId;
import module04.p13_comparators.C10SortedCollectionsAndQueues.Account;
import module04.p13_comparators.C10SortedCollectionsAndQueues.PaymentWorkQueue;
import module04.p13_comparators.C10SortedCollectionsAndQueues.Task;
import module04.p13_comparators.Payment.Status;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NavigableMap;
import java.util.NoSuchElementException;
import java.util.PriorityQueue;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * One nested class per lesson, in study order: C01 (beginner) to C12 (advanced).
 */
class ComparatorsTest {

    private static List<Long> ids(List<Payment> payments) {
        return payments.stream().map(Payment::id).toList();
    }

    private static List<String> names(List<Task> tasks) {
        return tasks.stream().map(Task::name).toList();
    }

    @Nested
    class C01_ComparableNaturalOrder {
        @Test
        void naturalOrderSortsAccountIds() {
            var sorted = C01ComparableNaturalOrder.sortedCopy(List.of(new AccountId(30),
                    new AccountId(10),
                    new AccountId(20)));
            assertEquals(List.of(new AccountId(10), new AccountId(20), new AccountId(30)), sorted);
        }

        @Test
        void onlyTheSignOfCompareToMatters() {
            assertEquals(2, "c".compareTo("a"));                          // not 1: never test == 1 or == -1
            assertEquals("after", C01ComparableNaturalOrder.describe("c".compareTo("a")));
            assertEquals("before", C01ComparableNaturalOrder.describe("a".compareTo("c")));
            assertEquals("same position", C01ComparableNaturalOrder.describe("a".compareTo("a")));
        }

        @Test
        void stringNaturalOrderIsByCharCode() {
            var sorted = C01ComparableNaturalOrder.sortedCopy(List.of("alpha", "Zeta", "9", "10"));
            assertEquals(List.of("10", "9", "Zeta", "alpha"), sorted);    // digits < upper case < lower case
        }

        @Test
        void treeSetStaysSortedAndUsesCompareToForDuplicates() {
            var ids = C01ComparableNaturalOrder.sortedIds(List.of(new AccountId(5), new AccountId(1), new AccountId(5)));
            assertEquals(List.of(new AccountId(1), new AccountId(5)), new ArrayList<>(ids));
        }

        @Test
        void compareToDoesNotOverflow() {
            assertTrue(new AccountId(Long.MIN_VALUE).compareTo(new AccountId(1)) < 0);
        }
    }

    @Nested
    class C02_ComparatorBasics {
        private final List<Payment> payments = List.of(
                Payment.of(1, "Acme", "30.00"),
                Payment.of(2, "Acme", "10.00"),
                Payment.of(3, "Acme", "20.00"));

        @Test
        void threeSpellingsSameOrder() {
            var anonymous = new ArrayList<>(payments);
            anonymous.sort(C02ComparatorBasics.BY_AMOUNT_ANONYMOUS);

            var lambda = new ArrayList<>(payments);
            lambda.sort(C02ComparatorBasics.BY_AMOUNT_LAMBDA);

            var factory = C02ComparatorBasics.byAmount(payments);

            assertEquals(List.of(2L, 3L, 1L), ids(factory));
            assertEquals(factory, anonymous);
            assertEquals(factory, lambda);
        }

        @Test
        void reversedAndMax() {
            assertEquals(List.of(1L, 3L, 2L), ids(C02ComparatorBasics.byAmountDescending(payments)));
            assertEquals(1L, C02ComparatorBasics.largest(payments).id());
        }

        @Test
        void listSortIsInPlaceSoImmutableListsThrow() {
            List<Payment> immutable = List.of(Payment.of(1, "Acme", "1"),
                    Payment.of(2, "Acme", "2"));
            assertThrows(UnsupportedOperationException.class, () -> immutable.sort(C02ComparatorBasics.BY_AMOUNT));
        }

        @Test
        void collectionsMaxThrowsOnEmptyButStreamMaxIsOptional() {
            assertThrows(NoSuchElementException.class, () -> C02ComparatorBasics.largest(List.of()));
            assertTrue(C02ComparatorBasics.largestIfAny(List.of()).isEmpty());
        }

        @Test
        void reverseNaturalOrder() {
            assertEquals(List.of("c", "b", "a"), C02ComparatorBasics.reverseNatural(List.of("b", "a", "c")));
        }
    }

    @Nested
    class C03_KeyExtractors {
        @Test
        void bigDecimalKeysCompareByValueNotScale() {
            assertEquals(0, C03KeyExtractors.BY_AMOUNT.compare(Payment.of(1, "A", "10.0"),
                    Payment.of(2, "A", "10.00")));
        }

        @Test
        void primitiveAndTimeKeys() {
            var list = new ArrayList<>(List.of(Payment.of(3, "A", "1"),
                    Payment.of(1, "A", "1"),
                    Payment.of(2, "A", "1")));
            list.sort(C03KeyExtractors.BY_ID);
            assertEquals(List.of(1L, 2L, 3L), ids(list));
            list.sort(C03KeyExtractors.OLDEST_FIRST.reversed());
            assertEquals(List.of(3L, 2L, 1L), ids(list));                  // created at epoch + id
        }

        @Test
        void keyWithItsOwnOrder() {
            var list = new ArrayList<>(List.of(Payment.of(1, "beta", "1"), Payment.of(2, "Alpha", "1"), Payment.of(3, "acme", "1")));
            list.sort(C03KeyExtractors.BY_MERCHANT_IGNORING_CASE);
            assertEquals(List.of("acme", "Alpha", "beta"), list.stream().map(Payment::merchant).toList());
        }

        @Test
        void derivedKey() {
            var list = new ArrayList<>(List.of(Payment.of(1, "A", "-50"), Payment.of(2, "A", "20"), Payment.of(3, "A", "-5")));
            list.sort(C03KeyExtractors.BY_ABSOLUTE_AMOUNT);
            assertEquals(List.of(3L, 2L, 1L), ids(list));
        }
    }

    @Nested
    class C04_MultiKeySorting {
        private final List<Payment> payments = List.of(
                Payment.of(1, "Acme", "10"), Payment.of(2, "Acme", "30"),
                Payment.of(3, "Zeta", "20"), Payment.of(4, "Acme", "30"));

        private List<Long> sortedIds(Comparator<Payment> cmp) {
            return ids(payments.stream().sorted(cmp).toList());
        }

        @Test
        void goodChainReversesOnlyTheAmount() {
            assertEquals(List.of(2L, 4L, 1L, 3L), sortedIds(C04MultiKeySorting.STATEMENT_ORDER));
            assertEquals(sortedIds(C04MultiKeySorting.STATEMENT_ORDER), sortedIds(C04MultiKeySorting::statementOrderByHand));
        }

        @Test
        void badChainReversesTheMerchantToo() {
            List<Long> bad = sortedIds(C04MultiKeySorting.REVERSED_TOO_MUCH);
            assertEquals(3L, bad.get(0));                                    // Zeta first: not what we wanted
            assertNotEquals(sortedIds(C04MultiKeySorting.STATEMENT_ORDER), bad);
        }

        @Test
        void threeWaysToTypeALambdaKeyAgree() {
            var expected = sortedIds(C04MultiKeySorting.MERCHANT_DESC_METHOD_REF);
            assertEquals(3L, expected.get(0));
            assertEquals(expected, sortedIds(C04MultiKeySorting.MERCHANT_DESC_TYPED_LAMBDA));
            assertEquals(expected, sortedIds(C04MultiKeySorting.MERCHANT_DESC_TYPE_WITNESS));
        }
    }

    @Nested
    class C05_NullHandling {
        private final List<Payment> payments = List.of(
                Payment.of(1, "A", "1").withReference("B"),
                Payment.of(2, "A", "1"),                          // no reference
                Payment.of(3, "A", "1").withReference("A"));

        @Test
        void bad_plainComparingThrowsOnANullKey() {
            var list = new ArrayList<>(payments);
            assertThrows(NullPointerException.class, () -> list.sort(C05NullHandling.BY_REFERENCE_UNSAFE));
        }

        @Test
        void good_nullKeysLast() {
            var list = new ArrayList<>(payments);
            list.sort(C05NullHandling.BY_REFERENCE_NULLS_LAST);
            assertEquals(List.of(3L, 1L, 2L), ids(list));
        }

        @Test
        void nullElementsFirst() {
            var list = new ArrayList<>(Arrays.asList(Payment.of(2, "A", "1"), null, Payment.of(1, "A", "1")));
            list.sort(C05NullHandling.NULL_ELEMENTS_FIRST);
            assertNull(list.get(0));
            assertEquals(1L, list.get(1).id());
        }

        @Test
        void treeMapNullKeyNeedsAComparatorThatAllowsIt() {
            assertThrows(NullPointerException.class, () -> new TreeMap<String, Integer>().put(null, 1));
            TreeMap<String, Integer> map = C05NullHandling.treeMapAllowingNullKey();
            map.put("b", 2);
            map.put(null, 0);
            assertNull(map.firstKey());
            assertEquals(0, map.get(null));
        }
    }

    @Nested
    class C06_TextOrdering {
        @Test
        void caseInsensitiveTotalKeepsBothSpellings() {
            var blind = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
            blind.addAll(List.of("acme", "ACME"));
            assertEquals(1, blind.size());                                   // one of them was dropped
            var total = new TreeSet<>(C06TextOrdering.CASE_INSENSITIVE_TOTAL);
            total.addAll(List.of("beta", "acme", "ACME"));
            assertEquals(List.of("ACME", "acme", "beta"), new ArrayList<>(total));
        }

        @Test
        void collatorPutsAccentsWhereReadersExpectThem() {
            List<String> words = List.of("zebra", "éclair", "eclair");
            assertEquals(List.of("eclair", "zebra", "éclair"), words.stream().sorted().toList());
            assertEquals(List.of("eclair", "éclair", "zebra"),
                    words.stream().sorted(C06TextOrdering.forLocale(Locale.FRENCH)).toList());
        }

        @Test
        void primaryStrengthIgnoresAccentsAndCase() {
            var cmp = C06TextOrdering.ignoringAccentsAndCase(Locale.FRENCH);
            assertEquals(0, cmp.compare("eclair", "Éclair"));
            assertTrue(cmp.compare("eclair", "zebra") < 0);
        }

        @Test
        void naturalOrderComparesNumbersInsideText() {
            List<String> invoices = List.of("INV-10", "INV-2", "INV-1", "INV-002", "INV-");
            assertEquals(List.of("INV-", "INV-002", "INV-1", "INV-10", "INV-2"), invoices.stream().sorted().toList());
            assertEquals(List.of("INV-", "INV-1", "INV-002", "INV-2", "INV-10"),
                    invoices.stream().sorted(C06TextOrdering.NATURAL).toList());
        }

        @Test
        void naturalOrderHandlesHugeNumbersAndKeepsTheContract() {
            assertTrue(C06TextOrdering.NATURAL.compare("A99999999999999999999", "A100000000000000000000") < 0);
            var samples = List.of("a1", "a01", "a2", "a10", "a", "b", "1", "01", "a1b", "a1a", "");
            assertEquals(List.of(), C08ComparatorContract.violations(C06TextOrdering.NATURAL, samples));
        }
    }

    @Nested
    class C07_CustomRankOrdering {
        @Test
        void enumsSortByDeclarationOrder() {
            var list = new ArrayList<>(List.of(
                    Payment.of(1, "A", "1").withStatus(Status.FAILED),
                    Payment.of(2, "A", "1").withStatus(Status.PENDING),
                    Payment.of(3, "A", "1").withStatus(Status.SETTLED)));
            list.sort(C07CustomRankOrdering.BY_LIFECYCLE);
            assertEquals(List.of(2L, 3L, 1L), ids(list));
        }

        @Test
        void explicitRankPutsFailuresFirstThenOldest() {
            var list = new ArrayList<>(List.of(
                    Payment.of(1, "A", "1").withStatus(Status.SETTLED),
                    Payment.of(2, "A", "1").withStatus(Status.PENDING),
                    Payment.of(3, "A", "1").withStatus(Status.FAILED),
                    Payment.of(4, "A", "1").withStatus(Status.FAILED)));
            list.sort(C07CustomRankOrdering.OPS_QUEUE);
            assertEquals(List.of(3L, 4L, 2L, 1L), ids(list));
        }

        @Test
        void bad_indexOfPutsUnknownValuesFirst() {
            var preferred = List.of("AED", "USD");
            var currencies = List.of("GBP", "USD", "EUR", "AED");
            assertEquals("GBP", currencies.stream().sorted(C07CustomRankOrdering.preferredFirstBroken(preferred)).toList().get(0));
            assertEquals(List.of("AED", "USD", "EUR", "GBP"),
                    currencies.stream().sorted(C07CustomRankOrdering.preferredFirst(preferred)).toList());
        }
    }

    @Nested
    class C08_ComparatorContract {
        @Test
        void subtractionOverflowGivesWrongAnswersAndBreaksTransitivity() {
            assertTrue(C08ComparatorContract.SUBTRACTION.compare(Integer.MIN_VALUE, 1) > 0);   // "MIN is bigger than 1"
            var samples = List.of(Integer.MIN_VALUE, 0, 1, Integer.MAX_VALUE);
            assertFalse(C08ComparatorContract.violations(C08ComparatorContract.SUBTRACTION, samples).isEmpty());
            assertEquals(List.of(), C08ComparatorContract.violations(C08ComparatorContract.SAFE, samples));
        }

        @Test
        void boxedIdentityIsNotAntisymmetric() {
            Integer a = 1000;
            Integer b = 1000;                                                 // a different object (cache is -128..127)
            assertEquals(1, C08ComparatorContract.BOXED_IDENTITY.compare(a, b));
            assertEquals(1, C08ComparatorContract.BOXED_IDENTITY.compare(b, a)); // both "bigger"
            assertFalse(C08ComparatorContract.violations(C08ComparatorContract.BOXED_IDENTITY, List.of(a, b)).isEmpty());
        }

        @Test
        void toleranceIsNotTransitiveSoTreeSetSizeDependsOnInsertionOrder() {
            var samples = List.of(0, 4, 8);
            assertFalse(C08ComparatorContract.violations(C08ComparatorContract.WITHIN_TOLERANCE, samples).isEmpty());
            assertEquals(1, C08ComparatorContract.treeSetSize(C08ComparatorContract.WITHIN_TOLERANCE, List.of(4, 0, 8)));
            assertEquals(2, C08ComparatorContract.treeSetSize(C08ComparatorContract.WITHIN_TOLERANCE, List.of(0, 8, 4)));
        }

        @Test
        void bucketingIsALegalWayToGroupCloseValues() {
            var samples = IntStream.rangeClosed(-25, 25).boxed().toList();
            assertEquals(List.of(), C08ComparatorContract.violations(C08ComparatorContract.BY_TEN_CENT_BUCKET, samples));
            assertEquals(0, C08ComparatorContract.BY_TEN_CENT_BUCKET.compare(11, 19));
            assertTrue(C08ComparatorContract.BY_TEN_CENT_BUCKET.compare(-1, 0) < 0);   // floorDiv, not /: -1 is bucket (خانة في جدول التجزئة) -1
        }
    }

    @Nested
    class C09_ConsistentWithEquals {
        private final List<Payment> payments = List.of(
                Payment.of(1, "A", "10.00"), Payment.of(2, "B", "10.00"), Payment.of(3, "C", "5.00"));

        @Test
        void bad_treeSetByAmountDropsDifferentPaymentsWithTheSameAmount() {
            assertEquals(2, C09ConsistentWithEquals.sortedSet(C09ConsistentWithEquals.BY_AMOUNT_ONLY, payments).size());
        }

        @Test
        void good_uniqueTieBreakerKeepsEveryPayment() {
            var set = C09ConsistentWithEquals.sortedSet(C09ConsistentWithEquals.BY_AMOUNT_THEN_ID, payments);
            assertEquals(List.of(3L, 1L, 2L), ids(new ArrayList<>(set)));
        }

        @Test
        void bigDecimalScaleSplitsHashSetButNotTreeSet() {
            var amounts = List.of(new BigDecimal("2.0"), new BigDecimal("2.00"));
            assertEquals(2, C09ConsistentWithEquals.hashSetOf(amounts).size());
            assertEquals(1, C09ConsistentWithEquals.treeSetOf(amounts).size());
        }

        @Test
        void caseInsensitiveLookupIsADeliberateUse() {
            TreeMap<String, String> merchants = C09ConsistentWithEquals.caseInsensitiveMap();
            merchants.put("ACME", "merchant-42");
            assertEquals("merchant-42", merchants.get("acme"));
            merchants.put("Acme", "merchant-43");                              // same key: value replaced
            assertEquals(1, merchants.size());
        }
    }

    @Nested
    class C10_SortedCollectionsAndQueues {
        @Test
        void bad_priorityQueueTiesAreNotFifo() {
            var queue = new PriorityQueue<>(C10SortedCollectionsAndQueues.BY_PRIORITY);
            var good = new PriorityQueue<>(C10SortedCollectionsAndQueues.BY_PRIORITY_THEN_ARRIVAL);
            List<String> arrival = List.of("A", "B", "C", "D", "E");
            for (int i = 0; i < arrival.size(); i++) {
                queue.add(new Task(arrival.get(i), 1, i));
                good.add(new Task(arrival.get(i), 1, i));
            }
            assertNotEquals(arrival, names(C10SortedCollectionsAndQueues.drain(queue)));
            assertEquals(arrival, names(C10SortedCollectionsAndQueues.drain(good)));
        }

        @Test
        void workQueueTakesByPriorityThenArrival_butIteratesInHeapOrder() throws InterruptedException {
            var queue = new PaymentWorkQueue();
            queue.submit("routine-1", 5);
            queue.submit("fraud-check", 1);
            queue.submit("routine-2", 5);
            queue.submit("chargeback", 1);
            List<String> taken = new ArrayList<>();
            List<String> heapOrder = queue.peekAllInHeapOrder();
            for (int i = 0; i < 4; i++) {
                taken.add(queue.take().name());
            }
            assertEquals(List.of("fraud-check", "chargeback", "routine-1", "routine-2"), taken);
            assertNotEquals(taken, heapOrder);
        }

        @Test
        void concurrentSkipListMapWithReverseComparator() {
            NavigableMap<Long, String> index = C10SortedCollectionsAndQueues.newestFirstIndex();
            index.put(1L, "p1");
            index.put(3L, "p3");
            index.put(2L, "p2");
            assertEquals(List.of(3L, 2L, 1L), new ArrayList<>(index.keySet()));
        }

        @Test
        void bad_mutatingASortKeyCorruptsTheSet() {
            var a = new Account("a", 10);
            var set = new TreeSet<>(C10SortedCollectionsAndQueues.BY_RISK);
            set.addAll(List.of(a, new Account("b", 20), new Account("c", 30)));
            C10SortedCollectionsAndQueues.rescoreInPlace(set, a, 40);
            assertFalse(set.contains(a));                                       // it is in there, but can't be found
            assertFalse(set.remove(a));
            assertEquals(3, set.size());
        }

        @Test
        void good_removeChangeReinsert() {
            var a = new Account("a", 10);
            var set = new TreeSet<>(C10SortedCollectionsAndQueues.BY_RISK);
            set.addAll(List.of(a, new Account("b", 20), new Account("c", 30)));
            C10SortedCollectionsAndQueues.rescore(set, a, 40);
            assertTrue(set.contains(a));
            assertEquals("a", set.last().id());
        }
    }

    @Nested
    class C11_StreamsStabilityTopN {
        private final List<Payment> payments = List.of(
                Payment.of(5, "Zeta", "40"), Payment.of(1, "Acme", "10"), Payment.of(4, "Acme", "70"),
                Payment.of(2, "Zeta", "15"), Payment.of(3, "acme", "25"), Payment.of(6, "Acme", "5"));

        @Test
        void twoStableSortsEqualOneChainedSort() {
            var twoSorts = C11StreamsStabilityTopN.byMerchantThenTimeUsingTwoSorts(payments);
            assertEquals(C11StreamsStabilityTopN.byMerchantThenTimeChained(payments), twoSorts);
            assertEquals(List.of(1L, 4L, 6L, 2L, 5L, 3L), ids(twoSorts));      // "Acme" < "Zeta" < "acme"
        }

        @Test
        void largestPerMerchantWithoutOptionals() {
            Map<String, Payment> largest = C11StreamsStabilityTopN.largestPerMerchant(payments);
            assertEquals(4L, largest.get("Acme").id());
            assertEquals(5L, largest.get("Zeta").id());
        }

        @Test
        void groupingIntoASortedMap() {
            var totals = C11StreamsStabilityTopN.totalsByMerchantSorted(payments);
            assertEquals(List.of("Acme", "acme", "Zeta"), new ArrayList<>(totals.keySet()));
            assertEquals(0, new BigDecimal("85").compareTo(totals.get("Acme")));
        }

        @Test
        void heapTopNMatchesSortTopN() {
            var many = IntStream.range(0, 500)
                    .mapToObj(i -> Payment.of(i, "M", String.valueOf((i * 7919) % 1000)))
                    .toList();
            for (int n : new int[]{1, 3, 10}) {
                assertEquals(C11StreamsStabilityTopN.topNBySorting(many, n), C11StreamsStabilityTopN.topNWithHeap(many, n));
            }
            assertEquals(List.of(4L, 5L), ids(C11StreamsStabilityTopN.topNWithHeap(payments, 2)));
        }

        @Test
        void cachedKeysCallTheExpensiveFunctionOncePerElement() {
            // shuffled amounts: TimSort sorts an already-ordered run in n-1 comparisons, which would hide the cost
            var many = IntStream.range(0, 200).mapToObj(i -> Payment.of(i, "M", String.valueOf((i * 7919) % 1000))).toList();
            AtomicInteger calls = new AtomicInteger();
            Function<Payment, BigDecimal> expensive = p -> {
                calls.incrementAndGet();
                return p.amount().multiply(new BigDecimal("3.6725"));          // stand-in for an FX lookup
            };
            var direct = C11StreamsStabilityTopN.sortByKeyDirect(many, expensive);
            int directCalls = calls.getAndSet(0);
            var cached = C11StreamsStabilityTopN.sortByKeyCached(many, expensive);
            assertEquals(direct, cached);
            assertEquals(200, calls.get());
            assertTrue(directCalls > 2 * 200, "direct calls: " + directCalls);
        }
    }

    @Nested
    class C12_DynamicSortSpec {
        private final List<Payment> payments = List.of(
                Payment.of(1, "beta", "10"), Payment.of(2, "Acme", "10"),
                Payment.of(3, "acme", "50"), Payment.of(4, "Beta", "30"));

        private List<Long> sortedIds(String spec) {
            return ids(payments.stream().sorted(C12DynamicSortSpec.parse(spec)).toList());
        }

        @Test
        void composesFieldsLeftToRightAndEndsWithTheId() {
            assertEquals(List.of(3L, 2L, 4L, 1L), sortedIds("merchant:asc, amount:DESC"));
            assertEquals(List.of(1L, 2L, 4L, 3L), sortedIds("amount"));          // tie on 10 broken by id
            assertEquals(List.of(1L, 2L, 3L, 4L), sortedIds(" "));
            assertEquals(List.of(1L, 2L, 3L, 4L), sortedIds(null));
        }

        @Test
        void rejectsUnknownFieldsDirectionsAndRepeats() {
            var unknown = assertThrows(IllegalArgumentException.class, () -> C12DynamicSortSpec.parse("cardNumber"));
            assertTrue(unknown.getMessage().contains("cannot sort by 'cardnumber'"));
            assertThrows(IllegalArgumentException.class, () -> C12DynamicSortSpec.parse("amount:up"));
            assertThrows(IllegalArgumentException.class, () -> C12DynamicSortSpec.parse("amount:asc:x"));
            assertThrows(IllegalArgumentException.class, () -> C12DynamicSortSpec.parse("amount,amount:desc"));
        }

        @Test
        void timeAndStatusAreSortable() {
            var withTimes = List.of(
                    Payment.of(1, "A", "1").withCreatedAt(Instant.parse("2026-01-02T00:00:00Z")),
                    Payment.of(2, "A", "1").withCreatedAt(Instant.parse("2026-01-01T00:00:00Z")).withStatus(Status.FAILED));
            assertEquals(List.of(2L, 1L), ids(withTimes.stream().sorted(C12DynamicSortSpec.parse("createdAt")).toList()));
            assertEquals(List.of(2L, 1L), ids(withTimes.stream().sorted(C12DynamicSortSpec.parse("status:desc")).toList()));
        }
    }
}
