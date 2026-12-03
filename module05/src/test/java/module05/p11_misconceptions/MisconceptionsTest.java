package module05.p11_misconceptions;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MisconceptionsTest {

    @Test
    void m01_bad_failureAppearsWhenReading_notWhenInserting() {
        List<BigDecimal> amounts = new ArrayList<>(List.of(new BigDecimal("5.00")));
        assertThrows(ClassCastException.class, () -> M01RawTypes.badTotal(amounts));
        assertEquals(2, amounts.size(), "the String is already inside the List<BigDecimal>");
    }

    @Test
    void m01_good_checkedViewRejectsTheInsert() {
        List<BigDecimal> amounts = new ArrayList<>();
        assertThrows(ClassCastException.class, () -> M01RawTypes.goodHandOver(amounts));
        assertTrue(amounts.isEmpty());
    }

    @Test
    void m02_bad_arrayStoreExceptionAtRuntime() {
        String[] ibans = {"DE89..."};
        assertThrows(ArrayStoreException.class, () -> M02CovariantArrays.badTagAll(ibans));
    }

    @Test
    void m02_good_wildcardListIsReadOnlyForTypes() {
        assertEquals(List.of("a", "1"), M02CovariantArrays.goodDescribeAll(List.of("a", 1)));
    }

    @Test
    void m03_bad_castDoesNotCheck_failureMovesToTheCaller() {
        var s = new M03UncheckedCast.BadSettings();
        s.put("fx.spread", new BigDecimal("0.0025"));
        Object silent = s.<Integer>get("fx.spread");   // no exception: nothing was checked
        assertInstanceOf(BigDecimal.class, silent);
        assertThrows(ClassCastException.class, () -> {
            Integer spread = s.get("fx.spread");        // fails here, in the caller
            assertNotNull(spread);
        });
    }

    @Test
    void m03_good_classTokenChecksAtRetrieval() {
        var s = new M03UncheckedCast.GoodSettings();
        s.put("fx.spread", new BigDecimal("0.0025"));
        assertEquals(new BigDecimal("0.0025"), s.get("fx.spread", BigDecimal.class));
        var e = assertThrows(ClassCastException.class, () -> s.get("fx.spread", Integer.class));
        assertTrue(e.getMessage().contains("Integer"));
    }

    @Test
    void m04_bad_varargsArrayIsObjectArray() {
        assertThrows(ClassCastException.class, () -> {
            String[] pair = M04GenericVarargs.badPickTwo("EUR", "USD");
            assertNotNull(pair);
        });
    }

    @Test
    void m04_good_listHasNoComponentTypeProblem() {
        List<String> pair = M04GenericVarargs.goodPickTwo("EUR", "USD");
        assertEquals(List.of("EUR", "USD"), pair);
    }

    @Test
    void m05_pecs_acceptsAnyNumberList_andCopiesIntoSupertypes() {
        List<Integer> fees = List.of(1, 2, 3);
        // M05Pecs.badSum(fees);  // does not compile: List<Integer> is not a List<Number>
        assertEquals(6.0, M05Pecs.badSum(new ArrayList<>(fees)), 0.0); // only works after copying into List<Number>
        assertEquals(6.0, M05Pecs.goodSum(fees), 0.0);
        List<Object> sink = new ArrayList<>();
        M05Pecs.copy(sink, fees);
        assertEquals(List.of(1, 2, 3), sink);
    }

    @Test
    void m06_bad_differentListsCollideBecauseOfErasure() {
        assertSame(new ArrayList<String>().getClass(), new ArrayList<Integer>().getClass());
        var r = new M06ErasedTypeArguments.BadRegistry();
        r.register(new ArrayList<>(List.of("EUR")));
        r.register(new ArrayList<>(List.of(1000)));
        assertEquals(1, r.size(), "the limits overwrote the currencies");
    }

    @Test
    void m06_good_typedKeysKeepBoth() {
        var r = new M06ErasedTypeArguments.GoodRegistry();
        r.register(M06ErasedTypeArguments.CURRENCIES, List.of("EUR"));
        r.register(M06ErasedTypeArguments.LIMITS, List.of(1000));
        assertEquals(2, r.size());
        assertEquals(List.of("EUR"), r.get(M06ErasedTypeArguments.CURRENCIES));
    }
}
