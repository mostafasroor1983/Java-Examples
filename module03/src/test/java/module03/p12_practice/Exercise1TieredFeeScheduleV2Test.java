package module03.p12_practice;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class Exercise1TieredFeeScheduleV2Test {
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
}
