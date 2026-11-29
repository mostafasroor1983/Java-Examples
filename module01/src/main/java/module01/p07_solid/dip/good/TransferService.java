package module01.p07_solid.dip.good;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * GOOD: depends on the Ledger (دفتر الأستاذ: السجل المحاسبي للقيود) abstraction (التجريد: إظهار الأساسي وإخفاء التفاصيل), injected by the caller.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code signum()}: -1, 0 or 1; the clean test for negative / zero / positive amounts.</li>
 * </ul>
 */
public final class TransferService {
    private final Ledger ledger;

    public TransferService(Ledger ledger) {
        this.ledger = Objects.requireNonNull(ledger, "ledger");
    }

    public void transfer(String from, String to, BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("amount must be positive");
        }
        if (from.equals(to)) {
            throw new IllegalArgumentException("from and to must differ");
        }
        ledger.record(from, to, amount);
    }
}
