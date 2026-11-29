package module01.p07_solid.dip.bad;

import java.math.BigDecimal;

/**
 * BAD: high-level policy (transfers) depends on a low-level detail (MySQL) and constructs it.
 * Impossible to unit-test without MySQL, impossible to swap the store.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code signum()}: -1, 0 or 1; the clean test for negative / zero / positive amounts.</li>
 * </ul>
 */
public class TransferService {
    private final MySqlLedger ledger = new MySqlLedger();

    public void transfer(String from, String to, BigDecimal amount) {
        if (amount.signum() <= 0) {
            throw new IllegalArgumentException("amount must be positive");
        }
        ledger.insert(from, to, amount);
    }

    public MySqlLedger ledger() {
        return ledger;
    }
}
