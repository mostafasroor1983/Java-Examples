package module03.p12_practice;

import module03.p12_practice.Exercise2TopMerchants.Spend;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/** Acceptance tests for the module03 practice exercises. */
class PracticeTest {
    private static BigDecimal d(String s) {
        return new BigDecimal(s);
    }

    private final Exercise1TieredFeeSchedule schedule = new Exercise1TieredFeeSchedule(
            Map.of(d("0"), d("1.0"), d("1000"), d("0.5"), d("10000"), d("0.25")), d("0.50"));

    @Test
    void exercise1_tierBoundariesAndMinimumFee() {
        assertEquals(d("1.0"), schedule.percentFor(d("999.99")));
        assertEquals(d("0.5"), schedule.percentFor(d("1000")), "lower bound inclusive");
        assertEquals(d("0.25"), schedule.percentFor(d("1000000")));
        assertEquals(d("0.50"), schedule.feeFor(d("10")), "minimum fee");
        assertEquals(d("5.00"), schedule.feeFor(d("1000")));
        assertEquals(d("1000"), schedule.nextThreshold(d("997")).orElseThrow());
        assertTrue(schedule.nextThreshold(d("20000")).isEmpty());
    }

    @Test
    void exercise1_invalidSchedules() {
        assertThrows(IllegalArgumentException.class, () -> new Exercise1TieredFeeSchedule(Map.of(d("100"), d("1")), d("0")),
                "gap below first tier");
        assertThrows(IllegalArgumentException.class,
                () -> new Exercise1TieredFeeSchedule(Map.of(d("0"), d("1"), d("1000"), d("0.5"), d("1000.00"), d("0.4")), d("0")),
                "1000 and 1000.00 are the same threshold");
        assertThrows(IllegalArgumentException.class, () -> schedule.feeFor(BigDecimal.ZERO));
    }

    @Test
    void exercise2_topKWithDeterministicTies() {
        var txns = List.of(new Spend("cafe", d("5")), new Spend("airline", d("400")), new Spend("grocer", d("60")),
                new Spend("cafe", d("55")), new Spend("bookshop", d("60")), new Spend("hotel", d("300")));
        assertEquals(List.of(new Spend("airline", d("400")), new Spend("hotel", d("300")), new Spend("bookshop", d("60"))),
                Exercise2TopMerchants.topK(txns, 3), "cafe (60) and grocer (60) lose the tie to bookshop alphabetically");
        assertEquals(5, Exercise2TopMerchants.topK(txns, 10).size());
        assertThrows(IllegalArgumentException.class, () -> Exercise2TopMerchants.topK(txns, 0));
    }

    @Test
    void exercise2_matchesFullSortOnRandomData() {
        Random rnd = new Random(3);
        List<Spend> txns = new ArrayList<>();
        for (int i = 0; i < 20_000; i++) txns.add(new Spend("m" + rnd.nextInt(500), BigDecimal.valueOf(rnd.nextInt(10_000), 2)));
        var top = Exercise2TopMerchants.topK(txns, 10);
        var all = Exercise2TopMerchants.topK(txns, 1_000); // effectively a full sort
        assertEquals(all.subList(0, 10), top);
    }
}
