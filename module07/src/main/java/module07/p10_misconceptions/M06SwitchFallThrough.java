package module07.p10_misconceptions;

import java.math.BigDecimal;

/**
 * Misconception 6: "Each case of a switch runs on its own."
 *
 * <p><b>Why it fails:</b> in the classic colon form ({@code case X:}) execution falls through into the next case
 * unless you write {@code break}. One missing {@code break} means a premium customer is charged the premium fee
 * AND the standard fee.
 *
 * <p><b>Fix:</b> the arrow form ({@code case X ->}) never falls through, and as a switch expression it must
 * produce a value for every input.
 *
 * <p><b>Takeaway:</b> use arrow switches; treat the colon form as legacy.
 */
public final class M06SwitchFallThrough {
    private M06SwitchFallThrough() {
    }

    public enum Tier { PREMIUM, STANDARD }

    /** BAD: missing break. */
    public static BigDecimal badFee(Tier tier) {
        BigDecimal fee = BigDecimal.ZERO;
        switch (tier) {
            case PREMIUM:
                fee = fee.add(new BigDecimal("0.50"));
                // missing break: falls into STANDARD
            case STANDARD:
                fee = fee.add(new BigDecimal("2.00"));
                break;
        }
        return fee;
    }

    /** GOOD. */
    public static BigDecimal goodFee(Tier tier) {
        return switch (tier) {
            case PREMIUM -> new BigDecimal("0.50");
            case STANDARD -> new BigDecimal("2.00");
        };
    }
}
