package module01.p07_solid.lsp.bad;

import java.math.BigDecimal;

/**
 * BAD: a subtype that strengthens preconditions (شرط مسبق يجب تحققه قبل التنفيذ) (no withdrawals at all).
 * Code written against Account breaks when handed a FixedDepositAccount.
 */
public class FixedDepositAccount extends Account {
    public FixedDepositAccount(BigDecimal balance) {
        super(balance);
    }

    @Override
    public void withdraw(BigDecimal amount) {
        throw new UnsupportedOperationException("fixed deposits cannot be withdrawn");
    }
}
