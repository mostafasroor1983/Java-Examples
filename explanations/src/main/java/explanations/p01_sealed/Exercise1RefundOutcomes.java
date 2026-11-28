package explanations.p01_sealed;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

/**
 * Exercise 1 (sealed hierarchy + exhaustive record-pattern switch) - refund outcomes to ledger postings. Reference solution.
 *
 * <p>A refund request ends in exactly one of: {@code FullRefund}, {@code PartialRefund}, {@code RefundRejected}. Each
 * accepted outcome produces balanced double-entry postings (debit merchant, credit customer); a rejection produces none.
 * Partial refunds must be strictly between zero and the original amount (otherwise they are a full refund or invalid).
 * The switch has no {@code default}: adding a new outcome type is a compile error until the posting rule exists.
 */
public final class Exercise1RefundOutcomes {
    private Exercise1RefundOutcomes() {
    }

    public sealed interface RefundOutcome permits FullRefund, PartialRefund, RefundRejected {
        String paymentId();
    }

    public record FullRefund(String paymentId, BigDecimal original) implements RefundOutcome { }

    public record PartialRefund(String paymentId, BigDecimal original, BigDecimal refunded) implements RefundOutcome {
        public PartialRefund {
            Objects.requireNonNull(refunded);
            if (refunded.signum() <= 0 || refunded.compareTo(original) >= 0) {
                throw new IllegalArgumentException("partial refund must be in (0, original)");
            }
        }
    }

    public record RefundRejected(String paymentId, String reason) implements RefundOutcome { }

    public record Posting(String account, BigDecimal amount) { }

    public static List<Posting> postings(RefundOutcome outcome, String merchantAccount, String customerAccount) {
        return switch (outcome) {
            case FullRefund(var id, var original) -> List.of(new Posting(merchantAccount, original.negate()), new Posting(customerAccount, original));
            case PartialRefund(var id, var original, var refunded) ->
                    List.of(new Posting(merchantAccount, refunded.negate()), new Posting(customerAccount, refunded));
            case RefundRejected r -> List.of();
        };
    }
}
