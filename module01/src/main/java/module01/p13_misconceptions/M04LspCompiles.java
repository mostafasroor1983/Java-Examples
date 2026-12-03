package module01.p13_misconceptions;

import java.math.BigDecimal;
import java.util.List;

/**
 * Misconception 4: "If the subclass compiles, it satisfies Liskov (مبدأ ليسكوف: النوع الفرعي يعمل حيث يُتوقع الأب) (LSP)."
 *
 * <p><b>Why it fails:</b> LSP is about behaviour, not types. A {@code FixedDeposit} that "is an" {@code Account}
 * but throws from {@code withdraw} breaks every caller written against {@code Account}: a month-end sweep that
 * withdraws fees from all accounts suddenly fails half-way.
 *
 * <p><b>Fix:</b> model capabilities separately: only types that can really withdraw implement
 * {@code Withdrawable}. The compiler now stops you from sweeping a fixed deposit.
 *
 * <p><b>Takeaway:</b> a subtype must accept everything the parent accepts and keep every promise the parent
 * makes. "Throws UnsupportedOperationException" in an override is a design smell.
 */
public final class M04LspCompiles {
    private M04LspCompiles() {
    }

    // ---- BAD --------------------------------------------------------------------------------------------
    public static class BadAccount {
        protected BigDecimal balance;

        public BadAccount(BigDecimal balance) {
            this.balance = balance;
        }

        public void withdraw(BigDecimal amount) {
            balance = balance.subtract(amount);
        }

        public BigDecimal balance() {
            return balance;
        }
    }

    public static final class BadFixedDeposit extends BadAccount {
        public BadFixedDeposit(BigDecimal balance) {
            super(balance);
        }

        @Override
        public void withdraw(BigDecimal amount) {
            throw new UnsupportedOperationException("locked until maturity");
        }
    }

    /** Written against the parent type; it trusts that every account can withdraw. */
    public static void chargeMonthlyFee(List<? extends BadAccount> accounts, BigDecimal fee) {
        for (BadAccount a : accounts) {
            a.withdraw(fee);
        }
    }

    // ---- GOOD -------------------------------------------------------------------------------------------
    public interface Account {
        BigDecimal balance();
    }

    public interface Withdrawable extends Account {
        void withdraw(BigDecimal amount);
    }

    public static final class CurrentAccount implements Withdrawable {
        private BigDecimal balance;

        public CurrentAccount(BigDecimal balance) {
            this.balance = balance;
        }

        @Override
        public void withdraw(BigDecimal amount) {
            balance = balance.subtract(amount);
        }

        @Override
        public BigDecimal balance() {
            return balance;
        }
    }

    /** Can be listed as an Account, but simply cannot be passed where withdrawing is required. */
    public record FixedDeposit(BigDecimal balance) implements Account {
    }

    public static void chargeMonthlyFeeSafely(List<? extends Withdrawable> accounts, BigDecimal fee) {
        for (Withdrawable a : accounts) {
            a.withdraw(fee);
        }
    }
}
