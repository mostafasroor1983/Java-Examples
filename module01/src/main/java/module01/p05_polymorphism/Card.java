package module01.p05_polymorphism;

import java.math.BigDecimal;
import java.math.RoundingMode;
/**
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code setScale(n, RoundingMode)}: fix the number of decimals; without a rounding mode (طريقة التقريب) it throws if digits would be lost.</li>
 * </ul>
 */

public record Card(String maskedPan, String scheme) implements PaymentMethod {
    private static final BigDecimal RATE = new BigDecimal("0.0150");

    @Override
    public BigDecimal fee(BigDecimal amount) {
        return amount.multiply(RATE).setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    public String describe() {
        return scheme + " card " + maskedPan;
    }
}
