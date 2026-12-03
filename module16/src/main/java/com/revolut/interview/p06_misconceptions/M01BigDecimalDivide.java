package com.revolut.interview.p06_misconceptions;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Misconception 1: "BigDecimal.divide just works."
 *
 * <p><b>Why it fails:</b> without a scale and rounding mode (طريقة التقريب), {@code divide} must return the EXACT result. 100 / 3
 * has no finite decimal expansion, so it throws {@code ArithmeticException: Non-terminating decimal expansion}.
 * Splitting a bill three ways crashes in the middle of the interview.
 *
 * <p><b>Fix:</b> {@code divide(divisor, 2, RoundingMode.HALF_EVEN)} for money; then deal with the remainder
 * (give the leftover cent to one share) so the parts add up to the total.
 *
 * <p><b>Takeaway:</b> every BigDecimal division needs a scale and a rounding mode, and a plan for the remainder.
 */
public final class M01BigDecimalDivide {
    private M01BigDecimalDivide() {
    }

    /** BAD. */
    public static BigDecimal badShare(BigDecimal total, int people) {
        return total.divide(BigDecimal.valueOf(people));
    }

    /** GOOD: rounded shares, with the remainder added to the first share so the sum is exact. */
    public static BigDecimal[] goodSplit(BigDecimal total, int people) {
        BigDecimal share = total.divide(BigDecimal.valueOf(people), 2, RoundingMode.DOWN);
        BigDecimal[] out = new BigDecimal[people];
        java.util.Arrays.fill(out, share);
        BigDecimal remainder = total.subtract(share.multiply(BigDecimal.valueOf(people)));
        out[0] = out[0].add(remainder);
        return out;
    }
}
