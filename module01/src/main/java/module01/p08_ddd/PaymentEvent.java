package module01.p08_ddd;

import module01.p02_immutability.Money;

import java.time.Instant;

/**
 * Immutable (غير قابل للتغيير بعد الإنشاء) domain events (حدث مجال: شيء مهم حدث في العمل) raised by {@link PaymentInstruction}. Sealed so that every consumer
 * (audit (التدقيق) log, notification, outbox (صندوق صادر: تُحفظ الرسالة مع البيانات في المعاملة نفسها ثم تُرسل) relay) can switch over them exhaustively.
 * Events carry identifiers and facts, never secrets (no full IBAN (رقم الحساب المصرفي الدولي), no card number).
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code sealed ... permits} (Java 17): only the listed types may extend/implement it, so a switch over it can be exhaustive (شمولية: تغطية كل الحالات الممكنة).</li>
 * </ul>
 */
public sealed interface PaymentEvent {
    String paymentId();

    Instant occurredAt();

    record Submitted(String paymentId, UserId maker, Money amount, int approvalsRequired, Instant occurredAt)
            implements PaymentEvent {
    }

    record ApprovalRecorded(String paymentId, UserId checker, int approvalsSoFar, Instant occurredAt)
            implements PaymentEvent {
    }

    record Released(String paymentId, Instant occurredAt) implements PaymentEvent {
    }

    record Rejected(String paymentId, UserId checker, String reason, Instant occurredAt) implements PaymentEvent {
    }
}
