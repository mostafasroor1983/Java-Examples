package module08.p10_misconceptions;

import java.util.UUID;
import java.util.function.Consumer;

/**
 * Misconception 6: "Exception messages are safe to show to clients."
 *
 * <p><b>Why it fails:</b> messages are written for developers and often include input data. Returning
 * {@code e.getMessage()} in an API error leaks a full card number (a PCI DSS (معيار أمان بيانات بطاقات الدفع) violation: the card-industry
 * security standard), internal hostnames or SQL.
 *
 * <p><b>Fix:</b> clients get a stable error code plus a reference id; the detailed (redacted (حجب البيانات الحساسة)) message goes
 * to the log under the same reference id so support can find it.
 *
 * <p><b>Takeaway:</b> separate what the client sees from what the operator sees.
 */
public final class M06LeakyMessages {
    private M06LeakyMessages() {
    }

    public record ApiError(String code, String message) {
    }

    /** BAD: returns the raw message. */
    public static ApiError badToApiError(RuntimeException e) {
        return new ApiError("ERROR", e.getMessage());
    }

    /** GOOD: generic text for the client, redacted details logged with a reference. */
    public static ApiError goodToApiError(RuntimeException e, Consumer<String> log) {
        String ref = UUID.randomUUID().toString();
        log.accept(ref + " " + redact(String.valueOf(e.getMessage())));
        return new ApiError("PAYMENT_REJECTED", "Payment could not be processed. Reference: " + ref);
    }

    /** Masks any 12-19 digit sequence except its last 4 digits. */
    static String redact(String text) {
        return text.replaceAll("\\b\\d{8,15}(\\d{4})\\b", "****$1");
    }
}
