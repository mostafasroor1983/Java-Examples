package module01.p07_solid.lsp.good;

import java.math.BigDecimal;
import java.util.List;

/**
 * GOOD (LSP): sweeps a fixed amount from each account. The parameter type {@code List<? extends WithdrawableAccount>}
 * lets the compiler reject accounts that cannot withdraw, instead of failing at runtime as in {@code lsp.bad}.
 * Not atomic across accounts: if one withdrawal throws, earlier ones stay applied (a real sweep needs a transaction).
 */
public final class SweepService {

    // check in compiling time that account is withdrawal using "? extends WithdrawableAccount".
    public BigDecimal sweep(List<? extends WithdrawableAccount> accounts,
                            BigDecimal amountEach) {
        BigDecimal total = BigDecimal.ZERO;
        for (WithdrawableAccount account : accounts) {
            account.withdraw(amountEach);
            total = total.add(amountEach);
        }
        return total;
    }
}
