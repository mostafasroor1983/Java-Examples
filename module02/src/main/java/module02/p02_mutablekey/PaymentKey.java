package module02.p02_mutablekey;

import java.util.Objects;

/** GOOD: immutable (غير قابل للتغيير بعد الإنشاء) key - a record. The hash cannot drift after insertion. */
public record PaymentKey(String merchantId, String orderId) {
    public PaymentKey {
        Objects.requireNonNull(merchantId, "merchantId");
        Objects.requireNonNull(orderId, "orderId");
    }
}
