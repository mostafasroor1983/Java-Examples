package module01.p06_composition;

import java.math.BigDecimal;

/**
 * A single fraud (الاحتيال) rule. Rules are composed, not inherited.
 */
@FunctionalInterface
public interface FraudCheck {
    /**
     * @return a reason string if the payment is rejected, or null if it passes.
     */
    String reject(String customerId, String merchantId,
                  BigDecimal amount, String country);
}
