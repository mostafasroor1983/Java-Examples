package explanations.p01_sealed;

import explanations.p01_sealed.Exercise1RefundOutcomes.*;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Acceptance tests for the explanations practice exercises. */
class PracticeTest {
    private static BigDecimal d(String s) {
        return new BigDecimal(s);
    }

    @Test
    void exercise1_balancedPostingsPerOutcome() {
        var full = Exercise1RefundOutcomes.postings(new FullRefund("P1", d("40.00")), "merchant", "customer");
        assertEquals(List.of(new Posting("merchant", d("-40.00")), new Posting("customer", d("40.00"))), full);
        var partial = Exercise1RefundOutcomes.postings(new PartialRefund("P2", d("40.00"), d("15.00")), "merchant", "customer");
        assertEquals(BigDecimal.ZERO.setScale(2), partial.stream().map(Posting::amount).reduce(BigDecimal.ZERO, BigDecimal::add), "zero-sum");
        assertEquals(List.of(), Exercise1RefundOutcomes.postings(new RefundRejected("P3", "chargeback in progress"), "m", "c"));
    }

    @Test
    void exercise1_partialRefundBounds() {
        assertThrows(IllegalArgumentException.class, () -> new PartialRefund("P", d("40"), d("40")), "that is a full refund");
        assertThrows(IllegalArgumentException.class, () -> new PartialRefund("P", d("40"), d("0")));
        assertThrows(IllegalArgumentException.class, () -> new PartialRefund("P", d("40"), d("41")));
    }

    @Test
    void exercise2_dailySummary() {
        Instant now = Instant.parse("2024-03-01T12:00:00Z");
        List<PaymentOutcome> outcomes = List.of(
                new Success("P1", d("10.00"), "A1", now), new Success("P2", d("5.50"), "A2", now),
                new Failure("P3", Failure.Reason.FRAUD, false), new Failure("P4", Failure.Reason.PROVIDER_ERROR, true),
                new Failure("P5", Failure.Reason.PROVIDER_ERROR, true),
                new Pending("P6", now.minusSeconds(1)), new Pending("P7", now), new Pending("P8", now.plusSeconds(60)));
        var s = Exercise2OutcomeSummary.summarise(outcomes, now);
        assertEquals(2, s.settledCount());
        assertEquals(d("15.50"), s.settledTotal());
        assertEquals(Map.of(Failure.Reason.FRAUD, 1, Failure.Reason.PROVIDER_ERROR, 2), s.failuresByReason());
        assertEquals("{FRAUD=1, PROVIDER_ERROR=2}", s.failuresByReason().toString(), "EnumMap: stable declaration order");
        assertEquals(2, s.retryableFailures());
        assertEquals(2, s.overduePending(), "checkAfter == now counts as due");
    }

    @Test
    void exercise2_emptyDay() {
        var s = Exercise2OutcomeSummary.summarise(List.of(), Instant.EPOCH);
        assertEquals(0, s.settledCount());
        assertEquals(BigDecimal.ZERO, s.settledTotal());
        assertTrue(s.failuresByReason().isEmpty());
    }
}
