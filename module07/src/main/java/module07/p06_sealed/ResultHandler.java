package module07.p06_sealed;

import java.math.BigDecimal;

/**
 * Consumers switch exhaustively over PaymentResult; no instanceof chains, no default branch.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>Pattern matching for switch (Java 21): {@code case Type t ->}; {@code when} adds a guard; no {@code default} needed for sealed types (تسلسل مختوم: الأنواع الفرعية محددة مسبقاً).</li>
 *   <li>Switch expression (Java 14): arrow cases, no fall-through, returns a value ({@code yield} inside a block).</li>
 * </ul>
 */
public final class ResultHandler {
    private ResultHandler() {
    }

    public static String customerMessage(PaymentResult r) {
        return switch (r) {
            case PaymentResult.Success s -> "Paid " + s.settledAmount() + " (auth " + s.authCode() + ")";
            case PaymentResult.Declined d when d.reason() == PaymentResult.DeclineReason.INSUFFICIENT_FUNDS -> "Top up your account and try again";
            case PaymentResult.Declined d -> "Payment declined: " + d.reason();
            case PaymentResult.Pending p -> "Processing, check back after " + p.retryAfter();
            case PaymentResult.Failed f when f.retryable() -> "Temporary problem, retrying";
            case PaymentResult.Failed f -> "Payment failed: " + f.error();
        };
    }

    public static int httpStatus(PaymentResult r) {
        return switch (r) {
            case PaymentResult.Success s -> 200;
            case PaymentResult.Pending p -> 202;
            case PaymentResult.Declined d -> 402;
            case PaymentResult.Failed f -> f.retryable() ? 503 : 500;
        };
    }

    /** Record deconstruction pattern (Java 21). */
    public static BigDecimal settledOrZero(PaymentResult r) {
        if (r instanceof PaymentResult.Success(String id, String auth, BigDecimal amount, var at)) {
            return amount;
        }
        return BigDecimal.ZERO;
    }
}
