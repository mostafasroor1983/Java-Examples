package module01.p07_solid.ocp.good;

import java.math.BigDecimal;

/**
 * Strategy for one payment type's fee. {@link FeeCalculator} picks the first policy whose {@link #supports} matches,
 * so new types are new classes, not new branches in a switch.
 */
public interface FeePolicy {
    boolean supports(String type);

    BigDecimal fee(BigDecimal amount);
}
