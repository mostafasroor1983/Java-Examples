package module01.p11_exercise2;

import java.math.BigDecimal;
import java.math.RoundingMode;
/**
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code setScale(n, RoundingMode)}: fix the number of decimals; without a rounding mode (طريقة التقريب) it throws if digits would be lost.</li>
 *   <li>{@code signum()}: -1, 0 or 1; the clean test for negative / zero / positive amounts.</li>
 * </ul>
 */

public final class PercentageFee implements FeeStrategy {
    private final BigDecimal rate;

    public PercentageFee(BigDecimal rate) {
        if (rate.signum() < 0) {
            throw new IllegalArgumentException("rate must be >= 0");
        }
        this.rate = rate;
    }

    @Override
    public BigDecimal fee(BigDecimal amount) {
        return amount.multiply(rate).setScale(2, RoundingMode.HALF_UP);
    }
}
