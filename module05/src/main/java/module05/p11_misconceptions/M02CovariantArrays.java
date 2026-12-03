package module05.p11_misconceptions;

import java.util.ArrayList;
import java.util.List;

/**
 * Misconception 2: "Arrays and generic lists follow the same typing rules."
 *
 * <p><b>Why it fails:</b> arrays are covariant (تغاير: النوع يتبع اتجاه الوراثة): a {@code String[]} IS an {@code Object[]}, so the compiler
 * lets you store an {@code Integer} into it, and the JVM throws {@code ArrayStoreException} at runtime.
 * Generics (الأنواع العامة) are invariant (ثابت يجب أن يبقى صحيحاً دائماً): a {@code List<String>} is NOT a {@code List<Object>}, so the same mistake does not
 * compile.
 *
 * <p><b>Fix:</b> prefer {@code List<T>} to {@code T[]} in APIs; use wildcards (حرف البدل ? في الأنواع العامة) ({@code List<? extends Object>})
 * when you only need to read.
 *
 * <p><b>Takeaway:</b> arrays check types at runtime; generics check them at compile time (EJ item 28).
 */
public final class M02CovariantArrays {
    private M02CovariantArrays() {
    }

    /** BAD: compiles, fails at runtime. */
    public static void badTagAll(Object[] references) {
        references[0] = 42;                // fine for Object[], fatal if the real array is String[]
    }

    /** GOOD: a reader accepts any list of anything; it cannot write a wrong type. */
    public static List<String> goodDescribeAll(List<?> references) {
        List<String> out = new ArrayList<>();
        for (Object r : references) {
            out.add(String.valueOf(r));
        }
        // references.add(42);  // does not compile: the bug is caught by the compiler
        return out;
    }
}
