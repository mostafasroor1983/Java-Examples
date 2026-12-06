package module06.p02_collectors;

import module06.p01_basics.Fixtures;
import module06.p01_basics.Transaction;
import module06.p02_collectors.DownstreamCollectors.PaymentBatch;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Fixture: A = t1 +2000.00, t2 -45.50, t3 -12.00, t6 -500.00 | B = t4 -300.00, t5 -1.99 | C = t7 +100.00 (no debits).
 */
class DownstreamCollectorsTest {
    private final List<Transaction> txs = Fixtures.sample();

    @Test
    void mappingJoiningTurnsEachGroupIntoOneString() {
        assertEquals(Map.of("A", "t1,t2,t3,t6", "B", "t4,t5", "C", "t7"),
                DownstreamCollectors.idsCsvByAccount(txs));
    }

    @Test
    void filteringKeepsEmptyGroupsButFilterFirstDropsThem() {
        Map<String, List<String>> kept = DownstreamCollectors.debitIdsPerAccount(txs);
        assertEquals(List.of("A", "B", "C"), List.copyOf(kept.keySet()));
        assertEquals(List.of("t2", "t3", "t6"), kept.get("A"));
        assertEquals(List.of(), kept.get("C"), "C has only a credit: present, empty list");

        Map<String, List<String>> dropped = DownstreamCollectors.debitIdsOnlyAccountsWithDebits(txs);
        assertEquals(List.of("A", "B"), List.copyOf(dropped.keySet()));
        assertNull(dropped.get("C"), "filter before groupingBy: C is gone, get() returns null");
    }

    @Test
    void flatMappingFlattensEachGroup() {
        List<PaymentBatch> batches = List.of(
                new PaymentBatch("M1", List.of(txs.get(0), txs.get(1))),
                new PaymentBatch("M2", List.of(txs.get(3))),
                new PaymentBatch("M1", List.of(txs.get(5), txs.get(6))));

        assertEquals(Map.of("M1", List.of("t1", "t2", "t6", "t7"), "M2", List.of("t4")),
                DownstreamCollectors.paymentIdsByMerchant(batches));
        assertEquals(Map.of("M1", Set.of("GBP", "USD"), "M2", Set.of("EUR")),
                DownstreamCollectors.currenciesByMerchant(batches));

        assertEquals(2, DownstreamCollectors.nestedWithoutFlatMapping(batches).get("M1").size(),
                "without flatMapping: two inner lists for M1, not four ids");
    }

    @Test
    void averagingLongIsADoubleAndTheExactVersionIsBigDecimal() {
        Map<String, Double> approx = DownstreamCollectors.averageTicketCents(txs);
        assertEquals(63937.5, approx.get("A"), 1e-9, "(200000 + 4550 + 1200 + 50000) / 4");
        assertEquals(15099.5, approx.get("B"), 1e-9);
        assertEquals(10000.0, approx.get("C"), 1e-9);

        Map<String, BigDecimal> exact = DownstreamCollectors.averageTicketExact(txs);
        assertEquals(new BigDecimal("639.38"), exact.get("A"), "639.375 -> HALF_EVEN -> 639.38 (7 is odd, so round up)");
        assertEquals(new BigDecimal("151.00"), exact.get("B"), "150.995 -> 151.00");
        assertEquals(new BigDecimal("100.00"), exact.get("C"));
    }
}
