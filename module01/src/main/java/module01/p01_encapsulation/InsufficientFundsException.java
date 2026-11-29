package module01.p01_encapsulation;

import java.math.BigDecimal;

/**
 * Thrown when a withdrawal would take {@code BankAccount} below zero. Unchecked: it signals a broken business
 * precondition (شرط مسبق يجب تحققه قبل التنفيذ), and the account state is left unchanged (the check happens before any mutation), so the operation is
 * failure-atomic (ذرّي عند الفشل: لا يترك أثراً جزئياً).
 */
public class InsufficientFundsException extends RuntimeException {
    public InsufficientFundsException(String accountId, BigDecimal balance, BigDecimal requested) {
        super("account " + accountId + " has " + balance + ", requested " + requested);
    }
}
