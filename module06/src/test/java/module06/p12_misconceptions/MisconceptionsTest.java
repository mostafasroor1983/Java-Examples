package module06.p12_misconceptions;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class MisconceptionsTest {

    @Test
    void m01_bad_countSkipsPeek() {
        List<String> audit = new ArrayList<>();
        assertEquals(3, M01PeekForLogic.badAuditAndCount(List.of("p1", "p2", "p3"), audit));
        assertTrue(audit.isEmpty(), "peek never ran");
    }

    @Test
    void m01_good_explicitSideEffect() {
        List<String> audit = new ArrayList<>();
        assertEquals(3, M01PeekForLogic.goodAuditAndCount(List.of("p1", "p2", "p3"), audit));
        assertEquals(List.of("p1", "p2", "p3"), audit);
    }

    private static final List<M02ToMapDuplicates.Payment> PAYMENTS = List.of(
            new M02ToMapDuplicates.Payment("shop", new BigDecimal("10")),
            new M02ToMapDuplicates.Payment("cafe", new BigDecimal("3")),
            new M02ToMapDuplicates.Payment("shop", new BigDecimal("5")));

    @Test
    void m02_bad_duplicateKeyThrows() {
        var e = assertThrows(IllegalStateException.class, () -> M02ToMapDuplicates.badTotals(PAYMENTS));
        assertTrue(e.getMessage().contains("Duplicate key"));
    }

    @Test
    void m02_good_mergeFunctionDecides() {
        assertEquals(Map.of("cafe", new BigDecimal("3"), "shop", new BigDecimal("15")),
                M02ToMapDuplicates.goodTotals(PAYMENTS));
    }

    @Test
    void m03_bad_secondTerminalOperationThrows() {
        assertThrows(IllegalStateException.class, () -> M03StreamReuse.badSummary(List.of(5, -1, 9)));
    }

    @Test
    void m03_good_freshStreamPerQuestion() {
        assertEquals("2/9", M03StreamReuse.goodSummary(List.of(5, -1, 9)));
    }

    @Test
    void m04_bad_toListIsUnmodifiable() {
        assertThrows(UnsupportedOperationException.class,
                () -> M04ToListIsImmutable.badSortedLargeAmounts(List.of(300, 50, 100)));
    }

    @Test
    void m04_good_explicitMutableList() {
        assertEquals(List.of(100, 300), M04ToListIsImmutable.goodSortedLargeAmounts(List.of(300, 50, 100)));
    }

    @Test
    void m05_bad_orElseCallsRemoteEvenOnCacheHit() {
        var s = new M05OrElseIsEager.RateService(Map.of("EURUSD", "1.0850"));
        assertEquals("1.0850", s.badRate("EURUSD"));
        assertEquals(1, s.remoteCalls());
    }

    @Test
    void m05_good_orElseGetOnlyOnMiss() {
        var s = new M05OrElseIsEager.RateService(Map.of("EURUSD", "1.0850"));
        assertEquals("1.0850", s.goodRate("EURUSD"));
        assertEquals(0, s.remoteCalls());
        assertEquals("1.0000", s.goodRate("GBPJPY"));
        assertEquals(1, s.remoteCalls());
    }

    @Test
    void m06_bad_nothingRunsWithoutATerminalOperation() {
        List<String> rejected = new ArrayList<>();
        M06LazyWithoutTerminal.badValidate(List.of("DE89", "XX00"), rejected);
        assertTrue(rejected.isEmpty());
    }

    @Test
    void m06_good_terminalOperationRunsThePipeline() {
        List<String> rejected = new ArrayList<>();
        assertEquals(List.of("DE89"), M06LazyWithoutTerminal.goodValidate(List.of("DE89", "XX00"), rejected));
        assertEquals(List.of("XX00"), rejected);
    }
}
