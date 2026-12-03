package module08.p10_misconceptions;

/**
 * Misconception 3: "Rethrowing with the same message keeps all the information."
 *
 * <p><b>Why it fails:</b> {@code new PaymentException(e.getMessage())} drops the original exception: its type,
 * its stack trace (where it really happened) and its own causes. On-call sees "Connection reset" with a
 * stack trace that starts in the wrapper.
 *
 * <p><b>Fix:</b> always pass the cause: {@code new PaymentException("context", e)}. Add context (which
 * payment, which step) in the message.
 *
 * <p><b>Takeaway:</b> wrap to add meaning, never to remove history.
 */
public final class M03WrappingLosesCause {
    private M03WrappingLosesCause() {
    }

    public static final class PaymentException extends RuntimeException {
        public PaymentException(String message) {
            super(message);
        }

        public PaymentException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    /** BAD. */
    public static void badCharge(String paymentId, Runnable call) {
        try {
            call.run();
        } catch (RuntimeException e) {
            throw new PaymentException(e.getMessage());
        }
    }

    /** GOOD. */
    public static void goodCharge(String paymentId, Runnable call) {
        try {
            call.run();
        } catch (RuntimeException e) {
            throw new PaymentException("charge failed for " + paymentId, e);
        }
    }
}
