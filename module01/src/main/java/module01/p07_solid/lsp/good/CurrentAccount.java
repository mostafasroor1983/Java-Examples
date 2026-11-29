package module01.p07_solid.lsp.good;

import java.math.BigDecimal;
/**
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code BigDecimal.compareTo}: compares the value; {@code equals} also compares the scale ({@code 2.0} is not equal to {@code 2.00}).</li>
 * </ul>
 */

public final class CurrentAccount implements WithdrawableAccount {
    private BigDecimal balance;

    public CurrentAccount(BigDecimal balance) {
        this.balance = balance;
    }

    @Override
    public void withdraw(BigDecimal amount) {
        if (balance.compareTo(amount) < 0) {
            throw new IllegalStateException("insufficient funds");
        }
        balance = balance.subtract(amount);
    }

    @Override
    public BigDecimal balance() {
        return balance;
    }
}
