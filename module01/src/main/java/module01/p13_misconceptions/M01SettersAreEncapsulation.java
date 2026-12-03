package module01.p13_misconceptions;

import java.math.BigDecimal;

/**
 * Misconception 1: "Encapsulation (التغليف: إخفاء الحالة الداخلية خلف الدوال) means private fields with getters and setters."
 *
 * <p><b>Why it fails:</b> a public {@code setBalance} lets any caller put the object into a state the business
 * forbids (a negative balance). The field is private, but the invariant (ثابت يجب أن يبقى صحيحاً دائماً) is not protected.
 *
 * <p><b>Fix:</b> expose intent-revealing operations ({@code deposit}, {@code withdraw}) that check the rule
 * before changing state, and no setter at all.
 *
 * <p><b>Takeaway:</b> encapsulation protects invariants, not fields. Ask "which states are legal?", not
 * "which fields need accessors?".
 */
public final class M01SettersAreEncapsulation {
    private M01SettersAreEncapsulation() {
    }

    /** BAD: private field, but the setter accepts anything. */
    public static final class BadAccount {
        private BigDecimal balance = BigDecimal.ZERO;

        public BigDecimal getBalance() {
            return balance;
        }

        public void setBalance(BigDecimal balance) {
            this.balance = balance;
        }
    }

    /** GOOD: the only ways to change the balance enforce the rule "never below zero". */
    public static final class GoodAccount {
        private BigDecimal balance = BigDecimal.ZERO;

        public BigDecimal balance() {
            return balance;
        }

        public void deposit(BigDecimal amount) {
            requirePositive(amount);
            balance = balance.add(amount);
        }

        public void withdraw(BigDecimal amount) {
            requirePositive(amount);
            if (balance.compareTo(amount) < 0) {
                throw new IllegalStateException("insufficient funds");
            }
            balance = balance.subtract(amount);
        }

        private static void requirePositive(BigDecimal amount) {
            if (amount.signum() <= 0) {
                throw new IllegalArgumentException("amount must be positive");
            }
        }
    }
}
