package module06.p01_basics;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;
/**
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code signum()}: -1, 0 or 1; the clean test for negative / zero / positive amounts.</li>
 * </ul>
 */

public record Transaction(String id, String accountId, String currency, BigDecimal amount, Category category, LocalDate date) {
    public enum Category { GROCERIES, TRANSPORT, TRANSFER, FX, FEES, SALARY }

    public Transaction {
        Objects.requireNonNull(id);
        Objects.requireNonNull(accountId);
        Objects.requireNonNull(currency);
        Objects.requireNonNull(amount);
        Objects.requireNonNull(category);
        Objects.requireNonNull(date);
    }

    public boolean isDebit() {
        return amount.signum() < 0;
    }
}
