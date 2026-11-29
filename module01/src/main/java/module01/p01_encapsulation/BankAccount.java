package module01.p01_encapsulation;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Encapsulation (التغليف: إخفاء الحالة الداخلية خلف الدوال): balance can only change through operations that preserve invariants (ثابت يجب أن يبقى صحيحاً دائماً)
 * (never negative, every change recorded). No setters, no exposed mutable (قابل للتغيير بعد الإنشاء) collections.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code isBlank()} / {@code strip()} (Java 11): empty-or-whitespace check / Unicode-aware {@code trim()}.</li>
 *   <li>{@code BigDecimal.compareTo}: compares the value; {@code equals} also compares the scale ({@code 2.0} is not equal to {@code 2.00}).</li>
 *   <li>{@code signum()}: -1, 0 or 1; the clean test for negative / zero / positive amounts.</li>
 *   <li>{@code Collections.unmodifiableX}: a read-only view; changes to the original still show through.</li>
 * </ul>
 */
public final class BankAccount {
    private final String accountId;
    private BigDecimal balance;
    private final List<String> history = new ArrayList<>();

    public BankAccount(String accountId, BigDecimal openingBalance) {
        if (accountId == null || accountId.isBlank()) {
            throw new IllegalArgumentException("accountId must not be blank");
        }
        if (openingBalance == null || openingBalance.signum() < 0) {
            throw new IllegalArgumentException("opening balance must be >= 0");
        }
        this.accountId = accountId;
        this.balance = openingBalance;
        history.add("OPEN " + openingBalance);
    }

    public synchronized void deposit(BigDecimal amount) {
        requirePositive(amount);
        balance = balance.add(amount);
        history.add("DEPOSIT " + amount);
    }

    public synchronized void withdraw(BigDecimal amount) {
        requirePositive(amount);
        if (balance.compareTo(amount) < 0) {
            throw new InsufficientFundsException(accountId, balance, amount);
        }
        balance = balance.subtract(amount);
        history.add("WITHDRAW " + amount);
    }

    public synchronized BigDecimal balance() {
        return balance;
    }

    public String accountId() {
        return accountId;
    }

    /** Defensive copy (نسخة دفاعية تمنع التعديل من الخارج): callers cannot rewrite history. */
    public synchronized List<String> history() {
        return Collections.unmodifiableList(new ArrayList<>(history));
    }

    private static void requirePositive(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("amount must be positive");
        }
    }
}
