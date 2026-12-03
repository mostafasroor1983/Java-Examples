package module05.p11_misconceptions;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;

/**
 * Misconception 1: "Raw types are just generics (الأنواع العامة) without the noise."
 *
 * <p><b>Why it fails:</b> a raw {@code List} switches type checking off. A legacy helper can put a
 * {@code String} into your {@code List<BigDecimal>} with only a compiler warning. Nothing fails there; the
 * {@code ClassCastException} appears later, wherever someone reads the element (heap pollution (تلوث الكومة: متغير عام يشير إلى نوع خاطئ): a variable of a
 * generic type that refers to an object of the wrong type).
 *
 * <p><b>Fix:</b> never use raw types in new code. When you must pass a list to untyped legacy code, wrap it in
 * {@code Collections.checkedList}, which fails at the moment of the bad insert, pointing at the culprit.
 *
 * <p><b>Takeaway:</b> a raw type moves the error from compile time to an unrelated line at runtime.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code Collections.checkedList(list, Type.class)}: a view that type-checks every insert at runtime.</li>
 * </ul>
 */
public final class M01RawTypes {
    private M01RawTypes() {
    }

    /** Legacy code from before generics. */
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void legacyAppendAdjustment(List amounts) {
        amounts.add("10.00");              // a String, not a BigDecimal
    }

    /** BAD: passes the list as is; the failure surfaces when summing, far from the cause. */
    public static BigDecimal badTotal(List<BigDecimal> amounts) {
        legacyAppendAdjustment(amounts);
        BigDecimal total = BigDecimal.ZERO;
        for (BigDecimal a : amounts) {     // ClassCastException thrown here
            total = total.add(a);
        }
        return total;
    }

    /** GOOD: the checked view rejects the bad element at the insert. */
    public static void goodHandOver(List<BigDecimal> amounts) {
        legacyAppendAdjustment(Collections.checkedList(amounts, BigDecimal.class));
    }
}
