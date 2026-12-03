package module02.p13_misconceptions;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashSet;
import java.util.Set;

/**
 * Misconception 3: "BigDecimal.equals compares the numeric value."
 *
 * <p><b>Why it fails:</b> {@code BigDecimal.equals} compares value AND scale: {@code 10.0} and {@code 10.00} are
 * not equal and have different hash codes. Amounts parsed from different sources (one API sends "10.0", the
 * ledger (دفتر الأستاذ: السجل المحاسبي للقيود) stores "10.00") look like two different amounts, so de-duplication and map lookups miss.
 *
 * <p><b>Fix:</b> normalise the scale when the value enters the system (e.g. {@code setScale(2, HALF_EVEN)} for
 * EUR), or compare with {@code compareTo(...) == 0}. Never use {@code stripTrailingZeros} alone for money
 * ({@code 100} becomes {@code 1E+2}).
 *
 * <p><b>Takeaway:</b> for money, scale is part of the value: fix it at the boundary.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code compareTo}: numeric comparison ignoring scale; {@code 10.0} vs {@code 10.00} returns 0.</li>
 *   <li>{@code setScale(n, RoundingMode)}: fixes the number of decimal places, rounding if needed.</li>
 * </ul>
 */
public final class M03BigDecimalEquals {
    private M03BigDecimalEquals() {
    }

    /** BAD: stores amounts as received. */
    public static Set<BigDecimal> badDistinctAmounts(String... raw) {
        Set<BigDecimal> out = new HashSet<>();
        for (String r : raw) {
            out.add(new BigDecimal(r));
        }
        return out;
    }

    /** GOOD: one canonical scale per currency before the value is used as a key. */
    public static Set<BigDecimal> goodDistinctAmounts(String... raw) {
        Set<BigDecimal> out = new HashSet<>();
        for (String r : raw) {
            out.add(new BigDecimal(r).setScale(2, RoundingMode.HALF_EVEN));
        }
        return out;
    }
}
