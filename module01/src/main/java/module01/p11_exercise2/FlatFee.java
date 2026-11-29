package module01.p11_exercise2;

import java.math.BigDecimal;
/**
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code setScale(n, RoundingMode)}: fix the number of decimals; without a rounding mode (طريقة التقريب) it throws if digits would be lost.</li>
 *   <li>{@code signum()}: -1, 0 or 1; the clean test for negative / zero / positive amounts.</li>
 * </ul>
 */

public final class FlatFee implements FeeStrategy {
    private final BigDecimal flat;

    public FlatFee(BigDecimal flat) {
        if (flat.signum() < 0) {
            throw new IllegalArgumentException("flat must be >= 0");
        }
        this.flat = flat.setScale(2);
    }

    @Override
    public BigDecimal fee(BigDecimal amount) {
        return flat;
    }
}
