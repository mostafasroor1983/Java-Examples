package module03.p13_misconceptions;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.ConcurrentModificationException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MisconceptionsTest {

    @Test
    void m01_bad_forEachRemoveThrows_andIndexLoopSkips() {
        assertThrows(ConcurrentModificationException.class,
                () -> M01RemoveWhileIterating.badRemoveRefunds(List.of(10, -5, 20, 30)));
        // two refunds (استرداد المبلغ للعميل) in a row: the second slides into the removed slot and is skipped
        assertEquals(List.of(10, -6, 20), M01RemoveWhileIterating.badIndexLoop(List.of(10, -5, -6, 20)));
    }

    @Test
    void m01_good_removeIf() {
        assertEquals(List.of(10, 20), M01RemoveWhileIterating.goodRemoveRefunds(List.of(10, -5, -6, 20)));
    }

    @Test
    void m02_bad_addingToFixedSizeListsThrows() {
        assertThrows(UnsupportedOperationException.class,
                () -> M02FixedSizeLists.badWithFeeLine(List.of("PAYMENT")));
        assertThrows(UnsupportedOperationException.class,
                () -> M02FixedSizeLists.badWithFeeLine(Arrays.asList("PAYMENT")));
        assertEquals("CHANGED", M02FixedSizeLists.writeThrough(new String[]{"ORIGINAL"})[0]);
    }

    @Test
    void m02_good_copyBeforeModifying() {
        assertEquals(List.of("PAYMENT", "FEE"), M02FixedSizeLists.goodWithFeeLine(List.of("PAYMENT")));
    }

    @Test
    void m03_bad_removesByIndex() {
        assertEquals(List.of(7, 1, 9), M03RemoveIntVsObject.badCancel(List.of(7, 1, 3, 9), 2));
    }

    @Test
    void m03_good_removesTheValue() {
        assertEquals(List.of(7, 1, 3), M03RemoveIntVsObject.goodCancel(List.of(7, 1, 3, 9), 9));
        assertEquals(List.of(7, 1, 9), M03RemoveIntVsObject.goodCancel(List.of(7, 1, 3, 9), 3));
    }

    @Test
    void m04_bad_hashOrderIsNotInsertionOrder() {
        List<String> timeOrder = List.of("c", "b", "a");
        assertEquals(List.of("a", "b", "c"), M04HashMapOrder.badStatementOrder(timeOrder));
    }

    @Test
    void m04_good_linkedHashMapKeepsInsertionOrder() {
        List<String> timeOrder = List.of("c", "b", "a");
        assertEquals(timeOrder, M04HashMapOrder.goodStatementOrder(timeOrder));
    }

    @Test
    void m05_bad_paymentWithSameAmountIsDropped() {
        var set = M05ComparatorDefinesEquality.badByAmount();
        set.add(new M05ComparatorDefinesEquality.Payment("p-1", new BigDecimal("100.00")));
        assertFalse(set.add(new M05ComparatorDefinesEquality.Payment("p-2", new BigDecimal("100.00"))));
        assertEquals(1, set.size());
    }

    @Test
    void m05_good_tieBreakerKeepsBoth() {
        var set = M05ComparatorDefinesEquality.goodByAmount();
        set.add(new M05ComparatorDefinesEquality.Payment("p-1", new BigDecimal("100.00")));
        assertTrue(set.add(new M05ComparatorDefinesEquality.Payment("p-2", new BigDecimal("100.00"))));
        assertEquals(2, set.size());
    }

    @Test
    void m06_bad_iterationIsHeapOrder() {
        List<Integer> input = List.of(5, 1, 4, 2, 3);
        List<Integer> iterated = M06PriorityQueueIteration.badInPriorityOrder(input);
        assertEquals(1, iterated.get(0), "only the head is guaranteed");
        List<Integer> sorted = new ArrayList<>(input);
        sorted.sort(null);
        assertNotEquals(sorted, iterated);
    }

    @Test
    void m06_good_pollGivesPriorityOrder() {
        assertEquals(List.of(1, 2, 3, 4, 5), M06PriorityQueueIteration.goodInPriorityOrder(List.of(5, 1, 4, 2, 3)));
    }
}
