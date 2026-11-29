package module02.p09_exercise1;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Ledger (دفتر الأستاذ: السجل المحاسبي للقيود) keyed by a buggy PaymentRef. Demonstrates the symptom; see PaymentLedgerFixed.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code Optional.ofNullable(x)}: empty if {@code x} is {@code null}.</li>
 * </ul>
 */
public class PaymentLedger {
    private final Map<PaymentRef, BigDecimal> entries = new HashMap<>();

    // BUG: PaymentRef overrides equals but not hashCode, so equal refs hash to different buckets (خانة في جدول التجزئة):
    // lookups miss existing entries and the same payment can be stored twice.
    // (PaymentRef's fields are final, so this is NOT the mutable-key bug - see module02.p02_mutablekey.)
    public void record(PaymentRef ref, BigDecimal amount) {
        entries.put(ref, amount);
    }

    public Optional<BigDecimal> find(PaymentRef ref) {
        return Optional.ofNullable(entries.get(ref));
    }

    public int size() {
        return entries.size();
    }
}
