package module06.p11_practice;

import module06.p11_practice.Exercise1MonthlyCashflow.Cashflow;
import module06.p11_practice.Exercise1MonthlyCashflow.Txn;
import module06.p11_practice.Exercise2DuplicatePaymentDetector.Payment;
import module06.p11_practice.Exercise2DuplicatePaymentDetector.SuspectedDuplicate;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Acceptance tests for the module06 practice exercises. */
class PracticeTest {
    private static BigDecimal d(String s) {
        return new BigDecimal(s);
    }

    @Test
    void exercise1_inflowOutflowNetPerMonthInOrder() {
        var txns = List.of(new Txn(LocalDate.of(2024, 2, 28), d("3000.00")), new Txn(LocalDate.of(2024, 1, 5), d("-1200.00")),
                new Txn(LocalDate.of(2024, 1, 25), d("3000.00")), new Txn(LocalDate.of(2024, 2, 2), d("-3500.10")),
                new Txn(LocalDate.of(2024, 2, 3), d("0.10")));
        var report = Exercise1MonthlyCashflow.byMonth(txns);
        assertEquals(List.of(YearMonth.of(2024, 1), YearMonth.of(2024, 2)), List.copyOf(report.keySet()));
        assertEquals(new Cashflow(d("3000.00"), d("1200.00")), report.get(YearMonth.of(2024, 1)));
        assertEquals(d("-500.00"), report.get(YearMonth.of(2024, 2)).net(), "exact: 3000.10 - 3500.10");
        assertEquals(List.of(YearMonth.of(2024, 2)), Exercise1MonthlyCashflow.negativeMonths(txns));
    }

    @Test
    void exercise1_monthWithOnlyOutflowHasZeroInflow() {
        var r = Exercise1MonthlyCashflow.byMonth(List.of(new Txn(LocalDate.of(2024, 3, 1), d("-5"))));
        assertEquals(new Cashflow(BigDecimal.ZERO, d("5")), r.get(YearMonth.of(2024, 3)));
        assertTrue(Exercise1MonthlyCashflow.byMonth(List.of()).isEmpty());
    }

    private static final Instant T0 = Instant.parse("2024-03-01T10:00:00Z");

    @Test
    void exercise2_detectsDoubleTapsOnly() {
        var payments = List.of(
                new Payment("p1", "A", "coffee", d("3.50"), T0),
                new Payment("p2", "A", "coffee", d("3.5"), T0.plusSeconds(20)),      // duplicate (scale differs)
                new Payment("p3", "A", "coffee", d("3.50"), T0.plusSeconds(3600)),   // an hour later: new coffee
                new Payment("p4", "B", "coffee", d("3.50"), T0.plusSeconds(5)),      // other account
                new Payment("p5", "A", "coffee", d("4.00"), T0.plusSeconds(10)),     // other amount
                new Payment("p6", "A", "books", d("3.50"), T0.plusSeconds(10)));     // other merchant (التاجر)
        assertEquals(List.of(new SuspectedDuplicate("p1", "p2", Duration.ofSeconds(20))),
                Exercise2DuplicatePaymentDetector.detect(payments, Duration.ofMinutes(2)));
    }

    @Test
    void exercise2_chainsAndValidation() {
        var triple = List.of(new Payment("x3", "A", "m", d("1"), T0.plusSeconds(60)), new Payment("x1", "A", "m", d("1"), T0),
                new Payment("x2", "A", "m", d("1"), T0.plusSeconds(30)));
        assertEquals(List.of("x1-x2", "x2-x3"), Exercise2DuplicatePaymentDetector.detect(triple, Duration.ofSeconds(30))
                .stream().map(s -> s.firstId() + "-" + s.secondId()).toList(), "window boundary inclusive");
        assertThrows(IllegalArgumentException.class, () -> Exercise2DuplicatePaymentDetector.detect(triple, Duration.ZERO));
    }
}
