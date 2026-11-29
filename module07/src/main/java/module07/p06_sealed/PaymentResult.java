package module07.p06_sealed;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

/**
 * Sealed hierarchy (تسلسل مختوم: الأنواع الفرعية محددة مسبقاً): the set of outcomes is closed, so a switch over it is exhaustive (شمولية: تغطية كل الحالات الممكنة) without `default`.
 * Adding a new outcome breaks compilation at every switch - which is exactly what you want.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code sealed ... permits} (Java 17): only the listed types may extend/implement it, so a switch over it can be exhaustive.</li>
 *   <li>Pattern matching for switch (Java 21): {@code case Type t ->}; {@code when} adds a guard; no {@code default} needed for sealed types.</li>
 *   <li>Switch expression (Java 14): arrow cases, no fall-through, returns a value ({@code yield} inside a block).</li>
 * </ul>
 */
public sealed interface PaymentResult permits PaymentResult.Success, PaymentResult.Declined, PaymentResult.Pending, PaymentResult.Failed {

    String paymentId();

    record Success(String paymentId, String authCode, BigDecimal settledAmount, Instant settledAt) implements PaymentResult {
        public Success {
            Objects.requireNonNull(paymentId);
            Objects.requireNonNull(authCode);
            Objects.requireNonNull(settledAmount);
            Objects.requireNonNull(settledAt);
        }
    }

    record Declined(String paymentId, DeclineReason reason) implements PaymentResult {
        public Declined {
            Objects.requireNonNull(paymentId);
            Objects.requireNonNull(reason);
        }
    }

    record Pending(String paymentId, Instant retryAfter) implements PaymentResult {
    }

    record Failed(String paymentId, String error, boolean retryable) implements PaymentResult {
    }

    enum DeclineReason { INSUFFICIENT_FUNDS, CARD_BLOCKED, FRAUD_SUSPECTED, LIMIT_EXCEEDED }

    default boolean isFinal() {
        return switch (this) {
            case Success s -> true;
            case Declined d -> true;
            case Pending p -> false;
            case Failed f -> !f.retryable();
        };
    }
}
