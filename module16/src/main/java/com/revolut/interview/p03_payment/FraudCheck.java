package com.revolut.interview.p03_payment;

/**
 * One fraud (الاحتيال) rule, evaluated before money moves. Returns {@code null} when the payment is clean, otherwise the decline
 * reason. Implementations must be fast and side-effect (أثر جانبي: تغيير حالة خارج الدالة) free (بلا أثر جانبي) because they run on every payment.
 */
@FunctionalInterface
public interface FraudCheck {
    /** @return null if clean, otherwise the reason to decline. */
    String evaluate(Payment payment);
}
