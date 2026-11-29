package explanations.p01_sealed;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

/**
 * Settled payment. One top-level type per file (Effective Java item 25, see module18).
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code signum()}: -1, 0 or 1; the clean test for negative / zero / positive amounts.</li>
 * </ul>
 */
record Success(String paymentId, BigDecimal settled, String authCode, Instant at) implements PaymentOutcome {
    Success {
        Objects.requireNonNull(paymentId);
        Objects.requireNonNull(settled);
        Objects.requireNonNull(authCode);
        Objects.requireNonNull(at);
        if (settled.signum() <= 0) throw new IllegalArgumentException("settled amount must be positive");
    }
}
