package module14.p12_misconceptions;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class MisconceptionsTest {

    @Test
    void m01_bad_identityComparisonWorksOnlyForSmallValues() {
        assertTrue(M01BoxedEquality.badLimitReached(100L, 100L), "cached range: looks fine in tests");
        assertFalse(M01BoxedEquality.badLimitReached(1000L, 1000L), "real amounts: limit never reached");
    }

    @Test
    void m01_good_valueComparison() {
        assertTrue(M01BoxedEquality.goodLimitReached(1000L, 1000L));
    }

    @Test
    void m02_bad_doubleDrifts() {
        assertNotEquals(1.0, M02DoubleForMoney.badTotal(10, 0.10));
        assertNotEquals(new BigDecimal("0.1"), new BigDecimal(0.1));
    }

    @Test
    void m02_good_decimalOrCentsAreExact() {
        assertEquals(new BigDecimal("1.00"), M02DoubleForMoney.goodTotal(10, "0.10"));
        assertEquals(100L, M02DoubleForMoney.goodTotalCents(10, 10));
        assertEquals(new BigDecimal("0.1"), BigDecimal.valueOf(0.1));
    }

    @Test
    void m03_bad_integerKeyNeverMatchesLongKey() {
        assertNull(M03MixedBoxedKeys.badFind(Map.of(42L, "alice"), 42));
    }

    @Test
    void m03_good_sameKeyType() {
        assertEquals("alice", M03MixedBoxedKeys.goodFind(Map.of(42L, "alice"), 42));
    }

    @Test
    void m04_bad_absOfMinValueIsNegative() {
        assertTrue(M04AbsCanBeNegative.badShard(Integer.MIN_VALUE, 10) < 0);
    }

    @Test
    void m04_good_floorModStaysInRange() {
        int shard = M04AbsCanBeNegative.goodShard(Integer.MIN_VALUE, 10);
        assertTrue(shard >= 0 && shard < 10);
        assertEquals(3, M04AbsCanBeNegative.goodShard(-7, 10));
    }

    @Test
    void m05_bad_overflowWrapsToNegative() {
        assertTrue(M05SilentOverflow.badAdd(Integer.MAX_VALUE, 1) < 0);
    }

    @Test
    void m05_good_addExactThrows() {
        assertThrows(ArithmeticException.class, () -> M05SilentOverflow.goodAdd(Integer.MAX_VALUE, 1));
    }

    @Test
    void m06_sameOutput_differentComplexity() {
        var lines = Collections.nCopies(2_000, "2026-12-02;CARD;-12.50");
        assertEquals(M06StringConcatInLoop.goodStatement(lines), M06StringConcatInLoop.badStatement(lines));
        // The difference is in cost, not output: measure with JMH (see docs), not with a unit test.
    }
}
