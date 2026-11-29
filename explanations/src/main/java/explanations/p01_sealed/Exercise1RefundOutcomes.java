package explanations.p01_sealed;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

/**
 * Exercise 1 (sealed hierarchy (تسلسل مختوم: الأنواع الفرعية محددة مسبقاً) + exhaustive (شمولية: تغطية كل الحالات الممكنة) record-pattern switch) - refund (استرداد المبلغ للعميل) outcomes to ledger (دفتر الأستاذ: السجل المحاسبي للقيود) postings (ترحيل: قيد يُسجَّل على حساب في الدفتر). Reference solution.
 *
 * <p>A refund request ends in exactly one of: {@code FullRefund}, {@code PartialRefund}, {@code RefundRejected}. Each
 * accepted outcome produces balanced double-entry (القيد المزدوج: كل مدين يقابله دائن بالمبلغ نفسه) postings (debit (قيد خصم من الحساب) merchant (التاجر), credit customer); a rejection produces none.
 * Partial refunds must be strictly between zero and the original amount (otherwise they are a full refund or invalid).
 * The switch has no {@code default}: adding a new outcome type is a compile error until the posting rule exists.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code sealed ... permits} (Java 17): only the listed types may extend/implement it, so a switch over it can be exhaustive.</li>
 *   <li>Record pattern (نمط السجل: فحص النوع وتفكيك الحقول معاً) (Java 21): {@code case Type(var a, var b) ->} checks the type and unpacks the record in one step.</li>
 *   <li>Pattern matching for switch (Java 21): {@code case Type t ->}; {@code when} adds a guard; no {@code default} needed for sealed types.</li>
 *   <li>Switch expression (Java 14): arrow cases, no fall-through, returns a value ({@code yield} inside a block).</li>
 *   <li>{@code BigDecimal.compareTo}: compares the value; {@code equals} also compares the scale ({@code 2.0} is not equal to {@code 2.00}).</li>
 *   <li>{@code signum()}: -1, 0 or 1; the clean test for negative / zero / positive amounts.</li>
 *   <li>{@code List.of}/{@code Set.of}/{@code Map.of}: immutable (غير قابل للتغيير بعد الإنشاء); no {@code null}s; {@code Set.of}/{@code Map.of} reject duplicates and have no fixed order.</li>
 * </ul>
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
