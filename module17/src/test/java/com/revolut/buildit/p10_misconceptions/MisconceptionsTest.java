package com.revolut.buildit.p10_misconceptions;

import com.revolut.buildit.p10_misconceptions.M05UnbalancedPostings.Posting;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MisconceptionsTest {

    @Test
    void m01_bad_collidingUrlsOverwriteEachOther() {
        var s = new M01HashCodeAsShortCode.BadShortener();
        String c1 = s.shorten("Aa");
        String c2 = s.shorten("BB");
        assertEquals(c1, c2);
        assertEquals("BB", s.resolve(c1), "the first link now points to the wrong target");
    }

    @Test
    void m01_good_counterCodesAreUnique() {
        var s = new M01HashCodeAsShortCode.GoodShortener();
        String c1 = s.shorten("Aa");
        String c2 = s.shorten("BB");
        assertNotEquals(c1, c2);
        assertEquals("Aa", s.resolve(c1));
        assertEquals("10", M01HashCodeAsShortCode.GoodShortener.base62(62));
    }

    private static final List<String> SERVERS = List.of("s1", "s2", "s3");

    @Test
    void m02_bad_overflowGivesNegativeIndex() {
        var lb = new M02RoundRobinOverflow.BadBalancer(SERVERS, Integer.MAX_VALUE);
        assertDoesNotThrow(lb::next);
        assertThrows(IndexOutOfBoundsException.class, lb::next);
    }

    @Test
    void m02_good_floorModSurvivesOverflow() {
        var lb = new M02RoundRobinOverflow.GoodBalancer(SERVERS, Integer.MAX_VALUE);
        for (int i = 0; i < 10; i++) {
            assertTrue(SERVERS.contains(lb.next()));
        }
    }

    @Test
    void m03_bad_vs_good_rounding() {
        BigDecimal eur = new BigDecimal("10.00");
        BigDecimal eurUsd = new BigDecimal("1.0857");
        BigDecimal usdGbp = new BigDecimal("0.7777");
        assertEquals(new BigDecimal("8.45"), M03RoundingEachStep.badConvert(eur, eurUsd, usdGbp));
        assertEquals(new BigDecimal("8.44"), M03RoundingEachStep.goodConvert(eur, eurUsd, usdGbp));
    }

    @Test
    void m04_bad_billingDayDriftsFrom31To28() {
        var dates = M04BillingDateDrift.badSchedule(LocalDate.of(2026, 1, 31), 3);
        assertEquals(List.of(LocalDate.of(2026, 2, 28), LocalDate.of(2026, 3, 28), LocalDate.of(2026, 4, 28)), dates);
    }

    @Test
    void m04_good_anchorKeepsEndOfMonth() {
        var dates = M04BillingDateDrift.goodSchedule(LocalDate.of(2026, 1, 31), 3);
        assertEquals(List.of(LocalDate.of(2026, 2, 28), LocalDate.of(2026, 3, 31), LocalDate.of(2026, 4, 30)), dates);
    }

    @Test
    void m05_bad_halfATransactionUnbalancesTheBooks() {
        var l = new M05UnbalancedPostings.BadLedger();
        l.post(new Posting("alice", new BigDecimal("-100")));
        // crash before the credit is posted
        assertEquals(new BigDecimal("-100"), l.sum());
    }

    @Test
    void m05_good_onlyBalancedTransactions() {
        var l = new M05UnbalancedPostings.GoodLedger();
        assertThrows(IllegalArgumentException.class,
                () -> l.record(List.of(new Posting("alice", new BigDecimal("-100")))));
        l.record(List.of(new Posting("alice", new BigDecimal("-100")), new Posting("bob", new BigDecimal("100"))));
        assertEquals(0, l.sum().signum());
        assertEquals(2, l.postings.size());
    }

    @Test
    void m06_bad_steadyClientIsStarvedForever() {
        var b = new M06TokenBucketRefill.BadBucket(1, 1000, 0);
        assertTrue(b.tryAcquire(0));
        int accepted = 0;
        for (long t = 600; t <= 6_000; t += 600) {
            if (b.tryAcquire(t)) accepted++;
        }
        assertEquals(0, accepted, "5.4 s at 1 token/s, yet nothing accepted");
    }

    @Test
    void m06_good_remainderCarriedOver() {
        var b = new M06TokenBucketRefill.GoodBucket(1, 1000, 0);
        assertTrue(b.tryAcquire(0));
        int accepted = 0;
        for (long t = 600; t <= 6_000; t += 600) {
            if (b.tryAcquire(t)) accepted++;
        }
        assertEquals(6, accepted, "one per elapsed second");
    }
}
