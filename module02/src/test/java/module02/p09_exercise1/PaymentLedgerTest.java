package module02.p09_exercise1;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class PaymentLedgerTest {

    @Test
    void buggyLedgerLosesPaymentsOnLookup() {
        PaymentLedger ledger = new PaymentLedger();
        PaymentRef paymentRef = new PaymentRef("m1", "o1");
        ledger.record(paymentRef, BigDecimal.TEN);
        PaymentRef lookup = new PaymentRef("m1", "o1");
        assertEquals(new PaymentRef("m1", "o1"), lookup, "equals says they are the same...");
        if (lookup.hashCode() != new PaymentRef("m1", "o1").hashCode()) {
            assertTrue(ledger.find(lookup).isEmpty(), "...but HashMap cannot find it");
        }

        //each PaymentRef object has its own hashCode regaredless the fields of object
        assertEquals(BigDecimal.TEN, ledger.find(paymentRef).get());

        // and duplicates pile up
        ledger.record(new PaymentRef("m1", "o1"), BigDecimal.TEN);
        assertEquals(2, ledger.size());
    }

    @Test
    void fixedLedgerIsIdempotentAndFindable() {
        PaymentLedgerFixed ledger = new PaymentLedgerFixed();
        assertTrue(ledger.record(new PaymentRefFixed("m1", "o1"), BigDecimal.TEN));
        assertFalse(ledger.record(new PaymentRefFixed("m1", "o1"), BigDecimal.TEN), "duplicate ignored");
        assertTrue(ledger.record(new PaymentRefFixed("m1", "o2"), BigDecimal.ONE));
        assertEquals(BigDecimal.TEN, ledger.find(new PaymentRefFixed("m1", "o1")).orElseThrow());
        assertEquals(2, ledger.size());
        assertEquals(new BigDecimal("11"), ledger.total());
    }


    @Test
    void stressTestEqualsWithoutHashCodeMissesAlmostEveryLookup() {
        final int count = 10_000;
        int misses = HashMapStress.countLookupMisses(count, i -> new PaymentRef("Key-" + i, "Value-" + i));
        // Identity hashes are random, so an equal key lands in the right bucket (خانة في جدول التجزئة) with the same hash only by
        // (very rare) chance. Asserting ">= 99%" instead of "== count" keeps the test deterministic (حتمي: النتيجة والترتيب نفسهما في كل تشغيل) in practice.
        assertTrue(misses >= count * 0.99, "expected nearly all lookups to miss, misses=" + misses);
    }

    @Test
    void stressTestCorrectHashCodeNeverMisses() {
        assertEquals(0, HashMapStress.countLookupMisses(10_000, i -> new PaymentRefFixed("Key-" + i, "Value-" + i)));
    }
}
