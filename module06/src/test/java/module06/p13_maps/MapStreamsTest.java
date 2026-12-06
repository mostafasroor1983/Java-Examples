package module06.p13_maps;

import module06.p01_basics.Fixtures;
import module06.p01_basics.Transaction;
import module06.p01_basics.Transaction.Category;
import module06.p13_maps.ListToMap.AccountDay;
import module06.p13_maps.ListToMap.Transfer;
import module06.p13_maps.MapToList.Balance;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Fixture (Fixtures.sample()):
 * <pre>
 *   t1 A GBP  2000.00 SALARY    2024-03-01
 *   t2 A GBP   -45.50 GROCERIES 2024-03-02
 *   t3 A GBP   -12.00 TRANSPORT 2024-03-02
 *   t4 B EUR  -300.00 TRANSFER  2024-03-03
 *   t5 B EUR    -1.99 FEES      2024-03-03
 *   t6 A GBP  -500.00 FX        2024-03-05
 *   t7 C USD   100.00 TRANSFER  2024-04-01
 * </pre>
 */
class MapStreamsTest {
    private final List<Transaction> txs = Fixtures.sample();

    private static BigDecimal d(String s) {
        return new BigDecimal(s);
    }

    private static Map<String, BigDecimal> balances() {
        Map<String, BigDecimal> m = new TreeMap<>();
        m.put("A", d("1442.50"));
        m.put("B", d("-301.99"));
        m.put("C", d("100.00"));
        m.put("D", d("1442.50"));
        return m;
    }

    @Nested
    class ListToMapTests {
        @Test
        void indexByIdIsALookupTableAndRejectsDuplicateIds() {
            Map<String, Transaction> byId = ListToMap.indexById(txs);
            assertEquals(7, byId.size());
            assertEquals("B", byId.get("t5").accountId());

            List<Transaction> withDuplicate = new ArrayList<>(txs);
            withDuplicate.add(txs.get(0));
            IllegalStateException e = assertThrows(IllegalStateException.class, () -> ListToMap.indexById(withDuplicate));
            assertTrue(e.getMessage().startsWith("Duplicate key t1"), e.getMessage());
        }

        @Test
        void linkedHashMapKeepsInputOrder() {
            List<Transaction> reversed = new ArrayList<>(txs);
            java.util.Collections.reverse(reversed);
            Map<String, BigDecimal> m = ListToMap.amountByIdInInputOrder(reversed);
            assertEquals(List.of("t7", "t6", "t5", "t4", "t3", "t2", "t1"), List.copyOf(m.keySet()));
        }

        @Test
        void toUnmodifiableMapCannotBeChanged() {
            Map<String, String> m = ListToMap.currencyByAccount(txs);
            assertEquals(Map.of("A", "GBP", "B", "EUR", "C", "USD"), m);
            assertThrows(UnsupportedOperationException.class, () -> m.put("D", "CHF"));
        }

        @Test
        void mergeFunctionsSumKeepFirstAndKeepMax() {
            Map<String, BigDecimal> net = ListToMap.netByAccount(txs);
            assertEquals(Map.of("A", d("1442.50"), "B", d("-301.99"), "C", d("100.00")), net);
            assertEquals(net, ListToMap.netByAccountGrouping(txs), "toMap+merge and groupingBy+reducing agree");
            assertEquals(List.of("A", "B", "C"), List.copyOf(net.keySet()), "TreeMap factory -> sorted keys");

            assertEquals(LocalDate.parse("2024-03-01"), ListToMap.firstSeenDateByAccount(txs).get("A"));

            Map<String, Transaction> latest = ListToMap.latestByAccount(txs);
            assertEquals("t6", latest.get("A").id());
            assertEquals("t5", latest.get("B").id(), "same date as t4: tie broken by id");
            assertEquals(latest, ListToMap.latestByAccountGrouping(txs));
        }

        @Test
        void groupingByKeepsAllValues() {
            Map<String, List<Transaction>> byAccount = ListToMap.byAccount(txs);
            assertEquals(4, byAccount.get("A").size());
            assertEquals(List.of("t1", "t2", "t3", "t6"), ListToMap.idsByAccount(txs).get("A"));
            assertEquals(Set.of("GBP"), ListToMap.currenciesByAccount(txs).get("A"));
        }

        @Test
        void enumMapIteratesInDeclarationOrder() {
            Map<Category, Long> counts = ListToMap.countByCategory(txs);
            assertEquals(List.of(Category.GROCERIES, Category.TRANSPORT, Category.TRANSFER, Category.FX, Category.FEES, Category.SALARY),
                    List.copyOf(counts.keySet()));
            assertEquals(2L, counts.get(Category.TRANSFER));
        }

        @Test
        void nestedGroupingAndRecordKeys() {
            var nested = ListToMap.netByCurrencyThenAccount(txs);
            assertEquals(List.of("EUR", "GBP", "USD"), List.copyOf(nested.keySet()));
            assertEquals(d("-301.99"), nested.get("EUR").get("B"));

            Map<AccountDay, BigDecimal> perDay = ListToMap.debitsByAccountDay(txs);
            assertEquals(d("57.50"), perDay.get(new AccountDay("A", LocalDate.parse("2024-03-02"))), "t2 + t3 on the same day");
            assertEquals(3, perDay.size());
        }

        @Test
        void partitioningByAlwaysHasBothKeys() {
            var parts = ListToMap.largeVsSmallIds(txs, d("300"));
            assertEquals(List.of("t1", "t4", "t6"), parts.get(true));
            assertEquals(List.of("t2", "t3", "t5", "t7"), parts.get(false));

            var nothingLarge = ListToMap.largeVsSmallIds(txs, d("1000000"));
            assertEquals(List.of(), nothingLarge.get(true), "empty list, not null");
        }

        @Test
        void oneElementCanFeedSeveralKeys() {
            List<Transfer> transfers = List.of(
                    new Transfer("x1", "A", "B", d("100")),
                    new Transfer("x2", "B", "C", d("30")),
                    new Transfer("x3", "C", "A", d("10")));
            assertEquals(Map.of("A", List.of("x1", "x3"), "B", List.of("x1", "x2"), "C", List.of("x2", "x3")),
                    ListToMap.transferIdsByAccount(transfers));

            Map<String, BigDecimal> net = ListToMap.netPositions(transfers);
            assertEquals(Map.of("A", d("-90"), "B", d("70"), "C", d("20")), net);
            assertEquals(0, net.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add).signum(), "netting sums to zero");
        }

        @Test
        void toMapRejectsNullValuesButCollectWithPutAllowsThem() {
            List<String> ids = List.of("p1", "p2");
            assertThrows(NullPointerException.class,
                    () -> ListToMap.referenceByIdBad(ids, id -> id.equals("p2") ? null : "REF-" + id));
            Map<String, String> m = ListToMap.referenceById(ids, id -> id.equals("p2") ? null : "REF-" + id);
            assertTrue(m.containsKey("p2"));
            assertNull(m.get("p2"));
        }
    }

    @Nested
    class MapToListTests {
        @Test
        void keysValuesAndEntries() {
            assertEquals(List.of("A", "B", "C", "D"), MapToList.accountIds(balances()));
            assertEquals(List.of(d("-301.99"), d("100.00"), d("1442.50"), d("1442.50")), MapToList.amountsAscending(balances()),
                    "values keep duplicates");
            assertEquals(new Balance("B", d("-301.99")), MapToList.toBalances(balances()).get(1));
        }

        @Test
        void topNIsDeterministicOnTies() {
            assertEquals(List.of(new Balance("A", d("1442.50")), new Balance("D", d("1442.50"))),
                    MapToList.topN(balances(), 2));
        }

        @Test
        void filterOnValueReturnKeys() {
            assertEquals(List.of("B"), MapToList.overdrawnAccounts(balances()));
        }

        @Test
        void flattenUndoesGroupingBy() {
            Map<String, List<Transaction>> grouped = ListToMap.byAccount(txs);
            List<Transaction> flat = MapToList.flatten(grouped);
            assertEquals(txs.size(), flat.size());
            assertEquals(Set.copyOf(txs), Set.copyOf(flat), "same elements; order is by account now");

            assertEquals(List.of("A:t1", "A:t2", "A:t3", "A:t6", "B:t4", "B:t5", "C:t7"),
                    MapToList.flattenWithKey(ListToMap.idsByAccount(txs)));
        }

        @Test
        void mapToStringAndToSingleValue() {
            assertEquals("{A=1442.50, B=-301.99, C=100.00, D=1442.50}", MapToList.format(balances()));
            assertEquals(d("2683.01"), MapToList.total(balances()));
        }

        @Test
        void roundTripListToMapToList() {
            assertEquals(List.of(new Balance("A", d("1442.50")), new Balance("B", d("-301.99")), new Balance("C", d("100.00"))),
                    MapToList.netBalancesReport(txs));
        }

        @Test
        void toListResultIsUnmodifiable() {
            List<String> ids = MapToList.accountIds(balances());
            assertThrows(UnsupportedOperationException.class, () -> ids.add("Z"));
        }
    }

    @Nested
    class MapToMapTests {
        @Test
        void filterAndTransformValues() {
            assertEquals(Map.of("A", d("1442.50"), "D", d("1442.50")), MapToMap.atLeast(balances(), d("1000")));
            Map<String, BigDecimal> eur = MapToMap.convert(balances(), d("1.1700"));
            assertEquals(d("1687.72"), eur.get("A"), "1442.50 * 1.17 = 1687.725 -> HALF_EVEN keeps the even digit 2");
        }

        @Test
        void transformingKeysCanCollideSoMergeIsRequired() {
            Map<String, BigDecimal> raw = new HashMap<>();
            raw.put("acc-1", d("10"));
            raw.put(" ACC-1 ", d("5"));
            raw.put("acc-2", d("1"));
            assertEquals(Map.of("ACC-1", d("15"), "ACC-2", d("1")), MapToMap.normaliseKeys(raw));
        }

        @Test
        void invertOneToOneAndManyToOne() {
            assertEquals(Map.of("A", "GB01", "B", "GB02"), MapToMap.invertOneToOne(Map.of("GB01", "A", "GB02", "B")));
            assertThrows(IllegalStateException.class, () -> MapToMap.invertOneToOne(Map.of("A", "GBP", "B", "GBP")));

            Map<String, String> ccy = Map.of("A", "GBP", "B", "EUR", "C", "GBP");
            assertEquals(Map.of("EUR", List.of("B"), "GBP", List.of("A", "C")), MapToMap.invertManyToOne(ccy));
        }

        @Test
        void mergeTwoMapsStreamAndLoopAgree() {
            Map<String, BigDecimal> a = Map.of("A", d("10"), "B", d("5"));
            Map<String, BigDecimal> b = Map.of("B", d("2"), "C", d("1"));
            Map<String, BigDecimal> expected = Map.of("A", d("10"), "B", d("7"), "C", d("1"));
            assertEquals(expected, MapToMap.mergeSum(a, b));
            assertEquals(expected, MapToMap.mergeSumLoop(a, b));
        }

        @Test
        void sortByValueNeedsLinkedHashMap() {
            LinkedHashMap<String, BigDecimal> sorted = MapToMap.sortedByValueDesc(balances());
            assertEquals(List.of("A", "D", "C", "B"), List.copyOf(sorted.keySet()));
        }

        @Test
        void summariseGroupsAndFlattenNested() {
            assertEquals(Map.of("A", 4, "B", 2, "C", 1), MapToMap.sizes(ListToMap.idsByAccount(txs)));
            assertEquals(Map.of("EUR/B", d("-301.99"), "GBP/A", d("1442.50"), "USD/C", d("100.00")),
                    MapToMap.flattenNested(ListToMap.netByCurrencyThenAccount(txs)));
        }

        @Test
        void inPlaceReplaceAllAndRemoveIf() {
            Map<String, BigDecimal> m = new TreeMap<>(Map.of("A", d("10.00"), "B", d("0.00"), "C", d("-4.00")));
            MapToMap.convertAndDropZerosInPlace(m, d("2"));
            assertEquals(Map.of("A", d("20.00"), "C", d("-8.00")), m);
        }
    }
}
