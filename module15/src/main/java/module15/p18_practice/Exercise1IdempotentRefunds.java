package module15.p18_practice;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Exercise 1 (invariant (ثابت يجب أن يبقى صحيحاً دائماً) under concurrency + idempotency (عدم التكرار: إعادة التنفيذ لا تغيّر النتيجة)) - partial refunds (استرداد المبلغ للعميل) of a captured card payment. Reference solution.
 *
 * <p>Invariants: the sum of refunds never exceeds the captured amount; each refund request (idempotency key (مفتاح عدم التكرار: يضمن تنفيذ الطلب مرة واحدة)) is applied
 * at most once and a retry (إعادة المحاولة) returns the original outcome; the same key with a different amount is a conflict. All state for
 * one payment is guarded by that payment's monitor, so different payments never contend.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code BigDecimal.compareTo}: compares the value; {@code equals} also compares the scale ({@code 2.0} is not equal to {@code 2.00}).</li>
 *   <li>{@code signum()}: -1, 0 or 1; the clean test for negative / zero / positive amounts.</li>
 *   <li>{@code putIfAbsent(k, v)}: inserts only if absent; returns the existing value, or {@code null} if it inserted.</li>
 *   <li>{@code ConcurrentHashMap}: thread-safe (آمن عند الاستخدام من عدة خيوط معاً) map; use {@code compute}/{@code merge}/{@code putIfAbsent} for atomic updates, never get-then-put.</li>
 * </ul>
 */
public final class Exercise1IdempotentRefunds {
    public enum Status { REFUNDED, EXCEEDS_REFUNDABLE, UNKNOWN_PAYMENT }

    public record Outcome(Status status, BigDecimal refundedTotal) { }

    public static final class ConflictException extends RuntimeException {
        private static final long serialVersionUID = 1L;

        public ConflictException(String key) {
            super("idempotency key reused with a different amount: " + key);
        }
    }

    private static final class PaymentState {
        final BigDecimal captured;
        BigDecimal refunded = BigDecimal.ZERO;                     // guarded by this
        final Map<String, BigDecimal> amountByKey = new HashMap<>(); // guarded by this
        final Map<String, Outcome> outcomeByKey = new HashMap<>();   // guarded by this
        final List<BigDecimal> refunds = new ArrayList<>();          // guarded by this

        PaymentState(BigDecimal captured) {
            this.captured = captured;
        }
    }

    private final Map<String, PaymentState> payments = new java.util.concurrent.ConcurrentHashMap<>();

    public void capture(String paymentId, BigDecimal amount) {
        if (amount.signum() <= 0) throw new IllegalArgumentException("amount must be positive");
        if (payments.putIfAbsent(paymentId, new PaymentState(amount)) != null) throw new IllegalStateException("already captured");
    }

    public Outcome refund(String paymentId, String idempotencyKey, BigDecimal amount) {
        Objects.requireNonNull(idempotencyKey);
        if (amount.signum() <= 0) throw new IllegalArgumentException("amount must be positive");
        PaymentState p = payments.get(paymentId);
        if (p == null) return new Outcome(Status.UNKNOWN_PAYMENT, BigDecimal.ZERO);
        synchronized (p) {
            BigDecimal previousAmount = p.amountByKey.get(idempotencyKey);
            if (previousAmount != null) {
                if (previousAmount.compareTo(amount) != 0) throw new ConflictException(idempotencyKey);
                return p.outcomeByKey.get(idempotencyKey); // retry: same answer, no second refund
            }
            Outcome outcome;
            if (p.refunded.add(amount).compareTo(p.captured) > 0) {
                outcome = new Outcome(Status.EXCEEDS_REFUNDABLE, p.refunded);
            } else {
                p.refunded = p.refunded.add(amount);
                p.refunds.add(amount);
                outcome = new Outcome(Status.REFUNDED, p.refunded);
            }
            p.amountByKey.put(idempotencyKey, amount);
            p.outcomeByKey.put(idempotencyKey, outcome);
            return outcome;
        }
    }

    public BigDecimal refundedTotal(String paymentId) {
        PaymentState p = payments.get(paymentId);
        if (p == null) return BigDecimal.ZERO;
        synchronized (p) {
            return p.refunded;
        }
    }

    public int refundCount(String paymentId) {
        PaymentState p = payments.get(paymentId);
        synchronized (p) {
            return p.refunds.size();
        }
    }
}
