package module01.p07_solid.ocp.good;

import java.math.BigDecimal;
import java.math.RoundingMode;
/**
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code setScale(n, RoundingMode)}: fix the number of decimals; without a rounding mode (طريقة التقريب) it throws if digits would be lost.</li>
 * </ul>
 */

public final class PercentageFeePolicy implements FeePolicy {
    private final String type;
    private final BigDecimal rate;

    public PercentageFeePolicy(String type, BigDecimal rate) {
        this.type = type;
        this.rate = rate;
    }

    @Override
    public boolean supports(String t) {
        return type.equals(t);
    }

    @Override
    public BigDecimal fee(BigDecimal amount) {
        return amount.multiply(rate).setScale(2, RoundingMode.HALF_UP);
    }
}
