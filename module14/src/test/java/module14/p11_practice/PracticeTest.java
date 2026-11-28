package module14.p11_practice;

import module14.p05_allocation.AllocationProbe;
import module14.p11_practice.Exercise2LazyLogger.Level;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** Acceptance tests for the module14 practice exercises. */
class PracticeTest {
    private static final LocalDate D = LocalDate.of(2024, 1, 1);

    @Test
    void exercise1_rangeAndMerchantSums() {
        var store = new Exercise1ColumnarTransactionStore(2);
        store.append(D, 1_000, 7);
        store.append(D.plusDays(1), 250, 8);
        store.append(D.plusDays(1), 250, 7);
        store.append(D.plusDays(5), -100, 7);
        assertEquals(500, store.sumBetween(D.plusDays(1), D.plusDays(1)), "both rows of the same day (first-match search)");
        assertEquals(1_400, store.sumBetween(D, D.plusDays(10)));
        assertEquals(0, store.sumBetween(D.plusDays(2), D.plusDays(4)));
        assertEquals(1_150, store.sumForMerchant(7));
        assertEquals(4, store.size());
        assertThrows(IllegalArgumentException.class, () -> store.append(D, 1, 1), "out of date order");
    }

    record Txn(LocalDate date, BigDecimal amount, String merchant) { }

    @Test
    void exercise1_allocatesFarLessThanObjects() {
        assumeTrue(AllocationProbe.supported());
        int n = 200_000;
        List<Txn> objects = new ArrayList<>();
        long objectBytes = AllocationProbe.allocatedBytes(() -> {
            for (int i = 0; i < n; i++) objects.add(new Txn(D.plusDays(i / 1000), BigDecimal.valueOf(1000 + i, 2), "m" + (i % 50)));
        });
        var store = new Exercise1ColumnarTransactionStore(n);
        long columnarBytes = AllocationProbe.allocatedBytes(() -> {
            for (int i = 0; i < n; i++) store.append(D.plusDays(i / 1000), 1000 + i, i % 50);
        });
        assertEquals(n, objects.size());
        assertTrue(columnarBytes < objectBytes / 3, "columnar " + columnarBytes + " vs objects " + objectBytes);
        assertEquals((long) n * 16, store.approxBytes());
    }

    @Test
    void exercise2_supplierNotEvaluatedWhenDisabled() {
        var log = new Exercise2LazyLogger(Level.INFO);
        AtomicInteger builds = new AtomicInteger();
        for (int i = 0; i < 1_000; i++) {
            log.log(Level.DEBUG, () -> { builds.incrementAndGet(); return "expensive " + List.of(1, 2, 3); });
        }
        assertEquals(0, builds.get(), "never built while DEBUG is off");
        log.log(Level.WARN, () -> { builds.incrementAndGet(); return "limit near"; });
        assertEquals(1, builds.get());
        assertEquals(List.of("WARN limit near"), log.lines());
    }

    @Test
    void exercise2_eagerAndLazyProduceSameOutput() {
        var eager = new Exercise2LazyLogger(Level.DEBUG);
        var lazy = new Exercise2LazyLogger(Level.DEBUG);
        eager.log(Level.DEBUG, "auth " + 42);
        lazy.log(Level.DEBUG, () -> "auth " + 42);
        assertEquals(eager.lines(), lazy.lines());
        assertFalse(new Exercise2LazyLogger(Level.ERROR).isEnabled(Level.WARN));
    }
}
