package module08.p01_hierarchy;

import java.math.BigDecimal;

/**
 * Business rejection: the account cannot cover the payment. Not retryable (retrying (إعادة المحاولة) gives the same answer), so callers
 * must decline rather than back off. Carries {@code available} and {@code requested} for the error response.
 */
public final class InsufficientFundsException extends PaymentException {
    private final BigDecimal available;
    private final BigDecimal requested;

    public InsufficientFundsException(String accountId, BigDecimal available, BigDecimal requested) {
        super("INSUFFICIENT_FUNDS", "account " + accountId + ": available " + available + ", requested " + requested);
        this.available = available;
        this.requested = requested;
    }

    public BigDecimal available() { return available; }
    public BigDecimal requested() { return requested; }

    @Override
    public boolean retryable() {
        return false;
    }
}
