package module18.misconceptions;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MisconceptionsTest {

    @Test
    void m01_bad_cloneSharesTheArray() {
        var prod = new M01CloneIsShallow.BadFeeSchedule(100, 50);
        var experiment = prod.clone();
        experiment.tiersBps[0] = 0;
        assertEquals(0, prod.tiersBps[0], "production pricing changed");
    }

    @Test
    void m01_good_copyConstructorIsIndependent() {
        var prod = new M01CloneIsShallow.GoodFeeSchedule(100, 50);
        var experiment = new M01CloneIsShallow.GoodFeeSchedule(prod).withTier(0, 0);
        assertEquals(100, prod.tier(0));
        assertEquals(0, experiment.tier(0));
    }

    @Test
    void m02_bad_callerBreaksTheValidatedPeriod() {
        Date start = new Date(1_000);
        Date end = new Date(2_000);
        var p = new M02CopyBeforeValidate.BadPeriod(start, end);
        end.setTime(0);
        assertFalse(p.isValid());
    }

    @Test
    void m02_good_immutableTypesCannotBeChangedLater() {
        Date start = new Date(1_000);
        Date end = new Date(2_000);
        var p = M02CopyBeforeValidate.GoodPeriod.of(start, end);
        end.setTime(0);
        assertEquals(Instant.ofEpochMilli(2_000), p.end());
    }

    @Test
    void m03_bad_nestedIteratorsGiveTooFewPairs() {
        var pairs = M03NestedIterators.badPairs(List.of("EUR", "USD", "GBP"), List.of("LDN", "NYC", "TKY"));
        assertEquals(List.of("EUR@LDN", "USD@NYC", "GBP@TKY"), pairs);
    }

    @Test
    void m03_good_forEachGivesEveryPair() {
        assertEquals(9, M03NestedIterators.goodPairs(List.of("EUR", "USD", "GBP"), List.of("LDN", "NYC", "TKY")).size());
    }

    @Test
    void m04_bad_comparators() {
        assertEquals(1, M04BrokenComparators.BAD_BOXED.compare(1000, 1000), "equal values not equal");
        assertTrue(M04BrokenComparators.BAD_SUBTRACTION.compare(Integer.MIN_VALUE, 1) > 0, "MIN sorted after 1");
        List<Integer> l = new ArrayList<>(List.of(1, Integer.MIN_VALUE));
        l.sort(M04BrokenComparators.BAD_SUBTRACTION);
        assertEquals(List.of(1, Integer.MIN_VALUE), l);
    }

    @Test
    void m04_good_libraryComparator() {
        assertEquals(0, M04BrokenComparators.GOOD.compare(1000, 1000));
        List<Integer> l = new ArrayList<>(List.of(1, Integer.MIN_VALUE));
        l.sort(M04BrokenComparators.GOOD);
        assertEquals(List.of(Integer.MIN_VALUE, 1), l);
    }

    @Test
    void m05_bad_ordinalShiftsMeaning() {
        assertEquals(M05OrdinalPersistence.StatusV2.PENDING, M05OrdinalPersistence.badRoundTrip(M05OrdinalPersistence.StatusV1.SETTLED));
    }

    @Test
    void m05_good_explicitCodesSurviveReordering() {
        String stored = M05OrdinalPersistence.Status.SETTLED.code();
        assertEquals(M05OrdinalPersistence.Status.SETTLED, M05OrdinalPersistence.Status.fromCode(stored));
    }

    @Test
    void m06_bad_optionalCanBeNullAndHasThreeEmptyStates() {
        assertNull(M06OptionalMisuse.badRecentPayments(" "));
        assertTrue(M06OptionalMisuse.badRecentPayments("new").isEmpty());
    }

    @Test
    void m06_good_emptyCollection() {
        assertEquals(List.of(), M06OptionalMisuse.goodRecentPayments(" "));
        assertEquals(List.of(), M06OptionalMisuse.goodRecentPayments("new"));
        assertEquals(List.of("p-1"), M06OptionalMisuse.goodRecentPayments("bob"));
    }
}
