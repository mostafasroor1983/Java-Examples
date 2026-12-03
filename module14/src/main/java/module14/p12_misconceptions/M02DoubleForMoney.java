package module14.p12_misconceptions;

import java.math.BigDecimal;

/**
 * Misconception 2: "double is fine for money if I round at the end."
 *
 * <p><b>Why it fails:</b> {@code double} is binary floating point: 0.10 has no exact representation, so ten
 * payments of 0.10 sum to 0.9999999999999999, and {@code new BigDecimal(0.1)} faithfully copies that error
 * (0.1000000000000000055511151231257827...). Rounding at the end hides some errors and creates others
 * (a balance check {@code total == 1.0} fails).
 *
 * <p><b>Fix:</b> {@code BigDecimal} created from a String or {@code BigDecimal.valueOf(double)} (which uses the
 * shortest decimal string), or {@code long} minor units (أصغر وحدة للعملة مثل السنت) (cents).
 *
 * <p><b>Takeaway:</b> money is decimal; store it in a decimal type or in integer cents.
 */
public final class M02DoubleForMoney {
    private M02DoubleForMoney() {
    }

    /** BAD. */
    public static double badTotal(int payments, double each) {
        double total = 0;
        for (int i = 0; i < payments; i++) {
            total += each;
        }
        return total;
    }

    /** GOOD. */
    public static BigDecimal goodTotal(int payments, String each) {
        BigDecimal amount = new BigDecimal(each);
        BigDecimal total = BigDecimal.ZERO;
        for (int i = 0; i < payments; i++) {
            total = total.add(amount);
        }
        return total;
    }

    /** GOOD in integer cents. */
    public static long goodTotalCents(int payments, long eachCents) {
        return Math.multiplyExact(eachCents, payments);
    }
}
