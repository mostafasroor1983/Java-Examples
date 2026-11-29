package module18.ch02;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Item 4 - Enforce noninstantiability with a private constructor.
 *
 * <p>Utility classes (static helpers only) should not be instantiable or subclassable. Making the class abstract does
 * not work (a subclass can be instantiated). A private constructor that throws {@link AssertionError} documents the
 * intent and also blocks reflective instantiation from inside the class.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code BigDecimal.divide}: pass a scale and {@code RoundingMode}, otherwise {@code 1/3} throws {@code ArithmeticException}.</li>
 *   <li>{@code RoundingMode.HALF_EVEN}: banker's rounding (تقريب المصرفيين: التعادل يذهب للرقم الزوجي), ties go to the even digit (no upward bias).</li>
 *   <li>{@code BigDecimal.valueOf(double)}: uses the double's shortest text; {@code new BigDecimal(0.1)} keeps the binary error.</li>
 * </ul>
 */
public final class Item04Noninstantiable {
    private Item04Noninstantiable() {
        throw new AssertionError("utility class - do not instantiate");
    }

    /** Basis points (نقطة أساس = 0.01٪) (1 bp = 0.01%) applied to an amount, rounded HALF_EVEN to 2 decimals. */
    public static BigDecimal applyBps(BigDecimal amount, int bps) {
        return amount.multiply(BigDecimal.valueOf(bps)).divide(BigDecimal.valueOf(10_000), 2, RoundingMode.HALF_EVEN);
    }
}
