package com.revolut.interview.p05_practice;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Exercise 1 (kata extension) - account with an arranged overdraft (سحب على المكشوف: رصيد سالب مسموح) and a one-off fee. Reference solution.
 *
 * <p>Rules: the balance may go negative down to {@code -overdraftLimit}; a withdrawal that would go below the limit is
 * DECLINED and changes nothing; the first time the balance crosses from >= 0 to < 0, a flat overdraft fee is charged in the
 * SAME critical section (المقطع الحرج الذي يحميه القفل) (and the fee itself may not push the balance beyond the limit, or the withdrawal is declined);
 * the statement records every movement including the fee. Thread-safe (آمن عند الاستخدام من عدة خيوط معاً) via a private lock.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code BigDecimal.compareTo}: compares the value; {@code equals} also compares the scale ({@code 2.0} is not equal to {@code 2.00}).</li>
 *   <li>{@code setScale(n, RoundingMode)}: fix the number of decimals; without a rounding mode (طريقة التقريب) it throws if digits would be lost.</li>
 *   <li>{@code signum()}: -1, 0 or 1; the clean test for negative / zero / positive amounts.</li>
 *   <li>{@code List.copyOf}/{@code Set.copyOf}/{@code Map.copyOf}: immutable (غير قابل للتغيير بعد الإنشاء) copies; reject {@code null}s.</li>
 * </ul>
 */
public final class Exercise1OverdraftAccount {
    public enum Result { OK, DECLINED }

    public record Entry(String type, BigDecimal amount, BigDecimal balanceAfter) { }

    private final Object lock = new Object();
    private final BigDecimal overdraftLimit;
    private final BigDecimal overdraftFee;
    private BigDecimal balance = BigDecimal.ZERO.setScale(2);  // guarded by lock
    private final List<Entry> statement = new ArrayList<>();   // guarded by lock

    public Exercise1OverdraftAccount(BigDecimal overdraftLimit, BigDecimal overdraftFee) {
        if (overdraftLimit.signum() < 0 || overdraftFee.signum() < 0) throw new IllegalArgumentException("must be >= 0");
        this.overdraftLimit = scale(overdraftLimit);
        this.overdraftFee = scale(overdraftFee);
    }

    private static BigDecimal scale(BigDecimal v) {
        return v.setScale(2, RoundingMode.UNNECESSARY);
    }

    public void deposit(BigDecimal amount) {
        BigDecimal a = positive(amount);
        synchronized (lock) {
            balance = balance.add(a);
            statement.add(new Entry("DEPOSIT", a, balance));
        }
    }

    public Result withdraw(BigDecimal amount) {
        BigDecimal a = positive(amount);
        synchronized (lock) {
            BigDecimal after = balance.subtract(a);
            boolean crossesIntoOverdraft = balance.signum() >= 0 && after.signum() < 0;
            BigDecimal afterFee = crossesIntoOverdraft ? after.subtract(overdraftFee) : after;
            if (afterFee.compareTo(overdraftLimit.negate()) < 0) return Result.DECLINED; // nothing changed
            balance = after;
            statement.add(new Entry("WITHDRAWAL", a, balance));
            if (crossesIntoOverdraft && overdraftFee.signum() > 0) {
                balance = afterFee;
                statement.add(new Entry("OVERDRAFT_FEE", overdraftFee, balance));
            }
            return Result.OK;
        }
    }

    public BigDecimal balance() {
        synchronized (lock) {
            return balance;
        }
    }

    public List<Entry> statement() {
        synchronized (lock) {
            return List.copyOf(statement);
        }
    }

    private static BigDecimal positive(BigDecimal amount) {
        Objects.requireNonNull(amount);
        if (amount.signum() <= 0) throw new IllegalArgumentException("amount must be positive");
        return scale(amount);
    }
}
