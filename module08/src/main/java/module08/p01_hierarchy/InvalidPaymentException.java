package module08.p01_hierarchy;

/**
 * The request itself is wrong (bad amount, currency, account). Not retryable: fix the input, do not resend it.
 */
public final class InvalidPaymentException extends PaymentException {
    public InvalidPaymentException(String message) {
        super("INVALID_PAYMENT", message);
    }

    @Override
    public boolean retryable() {
        return false;
    }
}
