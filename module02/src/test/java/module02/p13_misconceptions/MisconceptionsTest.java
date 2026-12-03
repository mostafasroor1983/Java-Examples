package module02.p13_misconceptions;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class MisconceptionsTest {

    @Test
    void m01_bad_equalIdsAreBothKeptInAHashSet() {
        Set<Object> ids = new HashSet<>();
        ids.add(new M01EqualsWithoutHashCode.BadPaymentId("p-1"));
        ids.add(new M01EqualsWithoutHashCode.BadPaymentId("p-1"));
        assertEquals(2, ids.size());
        assertFalse(ids.contains(new M01EqualsWithoutHashCode.BadPaymentId("p-1")));
    }

    @Test
    void m01_good_equalIdsCollapse() {
        Set<Object> ids = new HashSet<>();
        ids.add(new M01EqualsWithoutHashCode.GoodPaymentId("p-1"));
        ids.add(new M01EqualsWithoutHashCode.GoodPaymentId("p-1"));
        assertEquals(1, ids.size());
        assertTrue(ids.contains(new M01EqualsWithoutHashCode.GoodPaymentId("p-1")));
    }

    @Test
    void m02_bad_equalsIsNotSymmetric() {
        var plain = new M02SubclassEquality.Amount(BigDecimal.TEN);
        var tagged = new M02SubclassEquality.TaggedAmount(BigDecimal.TEN, "fee");
        assertTrue(plain.equals(tagged));
        assertFalse(tagged.equals(plain));
    }

    @Test
    void m02_good_compositionKeepsEqualsSymmetric() {
        var money = new M02SubclassEquality.Money(BigDecimal.TEN);
        var fee = new M02SubclassEquality.Fee(money, "fee");
        assertFalse(money.equals(fee));
        assertFalse(fee.equals(money));
        assertEquals(money, fee.amount());
    }

    @Test
    void m03_bad_sameAmountWithDifferentScaleCountsTwice() {
        assertEquals(2, M03BigDecimalEquals.badDistinctAmounts("10.0", "10.00").size());
        assertEquals(0, new BigDecimal("10.0").compareTo(new BigDecimal("10.00")));
    }

    @Test
    void m03_good_normalisedScaleCountsOnce() {
        assertEquals(1, M03BigDecimalEquals.goodDistinctAmounts("10.0", "10.00", "10").size());
    }

    @Test
    void m04_bad_finalFieldStillChangesThroughTheCallersList() {
        List<String> input = M04FinalIsImmutable.mutable("alice");
        var approvers = new M04FinalIsImmutable.BadApprovers(input);
        input.add("mallory");
        assertEquals(List.of("alice", "mallory"), approvers.names());
    }

    @Test
    void m04_good_copyIsolatesTheState() {
        List<String> input = M04FinalIsImmutable.mutable("alice");
        var approvers = new M04FinalIsImmutable.GoodApprovers(input);
        input.add("mallory");
        assertEquals(List.of("alice"), approvers.names());
        assertThrows(UnsupportedOperationException.class, () -> approvers.names().add("x"));
    }

    @Test
    void m05_bad_recordChangesAfterCreation() {
        List<String> ids = M04FinalIsImmutable.mutable("p-1");
        var batch = new M05RecordsAreDeeplyImmutable.BadBatch("b-1", ids);
        batch.paymentIds().add("p-999");
        assertEquals(2, batch.paymentIds().size());
    }

    @Test
    void m05_good_compactConstructorCopies() {
        List<String> ids = M04FinalIsImmutable.mutable("p-1");
        var batch = new M05RecordsAreDeeplyImmutable.GoodBatch("b-1", ids);
        ids.add("p-999");
        assertEquals(List.of("p-1"), batch.paymentIds());
        assertThrows(UnsupportedOperationException.class, () -> batch.paymentIds().add("x"));
    }

    @Test
    void m06_bad_sameBytesAreNotEqual() {
        var a = new M06RecordArrayEquality.BadSignature("k1", new byte[]{1, 2, 3});
        var b = new M06RecordArrayEquality.BadSignature("k1", new byte[]{1, 2, 3});
        assertNotEquals(a, b);
    }

    @Test
    void m06_good_contentEqualityAndNoLeaks() {
        byte[] raw = {1, 2, 3};
        var a = new M06RecordArrayEquality.GoodSignature("k1", raw);
        var b = new M06RecordArrayEquality.GoodSignature("k1", new byte[]{1, 2, 3});
        raw[0] = 9;
        a.bytes()[1] = 9;
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
    }
}
