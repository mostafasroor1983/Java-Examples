package module01.p03_abstraction;

import java.math.BigDecimal;

public record PaymentReceipt(String paymentId, BigDecimal amount, String currency,
                             String rail, String reference) {
}
