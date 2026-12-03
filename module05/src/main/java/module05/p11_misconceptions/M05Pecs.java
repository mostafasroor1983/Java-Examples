package module05.p11_misconceptions;

import java.util.List;

/**
 * Misconception 5: "A List&lt;Integer&gt; can be used where a List&lt;Number&gt; is expected."
 *
 * <p><b>Why it fails:</b> if it could, the callee might add a {@code Double} to your list of integers. So
 * generics (الأنواع العامة) are invariant (ثابت يجب أن يبقى صحيحاً دائماً) and a method declared {@code List<Number>} rejects {@code List<Integer>}. Developers
 * then "fix" it with raw types or copies.
 *
 * <p><b>Fix:</b> PECS (المنتج extends والمستهلك super) (Producer Extends, Consumer Super): a list you READ from is {@code ? extends T}, a list you
 * WRITE into is {@code ? super T}.
 *
 * <p><b>Takeaway:</b> wildcards (حرف البدل ? في الأنواع العامة) make APIs accept everything that is safe, and nothing that is not.
 */
public final class M05Pecs {
    private M05Pecs() {
    }

    /** BAD: only accepts exactly List&lt;Number&gt;; a List&lt;Integer&gt; of fees does not compile. */
    public static double badSum(List<Number> values) {
        double total = 0;
        for (Number n : values) {
            total += n.doubleValue();
        }
        return total;
    }

    /** GOOD: a producer of numbers. */
    public static double goodSum(List<? extends Number> values) {
        double total = 0;
        for (Number n : values) {
            total += n.doubleValue();
        }
        return total;
    }

    /** GOOD: reads Ts from src, writes Ts into dst. Works for Integer into List&lt;Number&gt; or List&lt;Object&gt;. */
    public static <T> void copy(List<? super T> dst, List<? extends T> src) {
        dst.addAll(src);
    }
}
