package com.revolut.interview.p06_misconceptions;

import java.math.BigDecimal;

/**
 * Misconception 3: "Callers will only pass sensible amounts."
 *
 * <p><b>Why it fails:</b> {@code withdraw(-50)} passes the "enough funds?" check (balance ≥ -50) and then
 * subtracts -50: the balance goes UP. {@code deposit(-50)} is a hidden withdrawal that skips the funds check.
 *
 * <p><b>Fix:</b> reject zero/negative amounts at the boundary, or better, make it impossible: a
 * {@code PositiveAmount} value type that validates once at construction.
 *
 * <p><b>Takeaway:</b> validate inputs, or make invalid values unrepresentable.
 */
public final class M03NegativeAmounts {
    private M03NegativeAmounts() {
    }

    /** BAD. */
    public static final class BadAccount {
        private BigDecimal balance;

        public BadAccount(BigDecimal balance) {
            this.balance = balance;
        }

        public void withdraw(BigDecimal amount) {
            if (balance.compareTo(amount) < 0) {
                throw new IllegalStateException("insufficient funds");
            }
            balance = balance.subtract(amount);
        }

        public BigDecimal balance() {
            return balance;
        }
    }

    /** An amount that cannot be zero or negative. */
    public record PositiveAmount(BigDecimal value) {
        public PositiveAmount {
            if (value == null || value.signum() <= 0) {
                throw new IllegalArgumentException("amount must be positive");
            }
        }
    }

    /** GOOD. */
    public static final class GoodAccount {
        private BigDecimal balance;

        public GoodAccount(BigDecimal balance) {
            this.balance = balance;
        }

        public void withdraw(PositiveAmount amount) {
            if (balance.compareTo(amount.value()) < 0) {
                throw new IllegalStateException("insufficient funds");
            }
            balance = balance.subtract(amount.value());
        }

        public BigDecimal balance() {
            return balance;
        }
    }
}
