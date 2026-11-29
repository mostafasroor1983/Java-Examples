package module01.p03_abstraction;

import java.math.BigDecimal;

/**
 * Immutable (غير قابل للتغيير بعد الإنشاء) result of a processed payment: id, amount, currency, the payment rail (شبكة الدفع، مثل البطاقات أو التحويل
 * البنكي) used, and the reference the customer sees. A record, so equality is by value.
 */
public record PaymentReceipt(String paymentId, BigDecimal amount, String currency,
                             String rail, String reference) {
}
