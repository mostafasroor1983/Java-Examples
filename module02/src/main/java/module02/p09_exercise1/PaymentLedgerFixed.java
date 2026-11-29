package module02.p09_exercise1;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Same ledger, correct key: idempotent record + reliable find.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code putIfAbsent(k, v)}: inserts only if absent; returns the existing value, or {@code null} if it inserted.</li>
 *   <li>{@code reduce(identity, op)}: the identity must be neutral and {@code op} associative (required for parallel).</li>
 *   <li>{@code Optional.ofNullable(x)}: empty if {@code x} is {@code null}.</li>
 * </ul>
 */
public class PaymentLedgerFixed {
    private final Map<PaymentRefFixed, BigDecimal> entries = new HashMap<>();

    /** Idempotent: re-recording the same reference does not double-count. */
    public boolean record(PaymentRefFixed ref, BigDecimal amount) {
        // if true => we record it, false the object ref is already in the map entries
        return entries.putIfAbsent(ref, amount) == null;
    }

    public Optional<BigDecimal> find(PaymentRefFixed ref) {
        return Optional.ofNullable(entries.get(ref));
    }

    public BigDecimal total() {
        return entries.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public int size() {
        return entries.size();
    }
}
