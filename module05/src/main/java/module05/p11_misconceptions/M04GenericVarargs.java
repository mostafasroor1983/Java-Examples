package module05.p11_misconceptions;

import java.util.List;

/**
 * Misconception 4: "Generic varargs (معاملات متغيرة العدد) are just a convenient array."
 *
 * <p><b>Why it fails:</b> a varargs parameter {@code T...} is an array created by the CALLER. Inside a generic
 * method the caller only knows {@code T}'s erasure (محو الأنواع: معاملات النوع تختفي وقت التشغيل), so it creates an {@code Object[]}. Returning that array
 * and assigning it to {@code String[]} throws {@code ClassCastException} even though the code has no visible
 * cast.
 *
 * <p><b>Fix:</b> do not expose or store the varargs array; return a {@code List<T>} ({@code List.of(a, b)}).
 * Use {@code @SafeVarargs} only on methods that just read the elements.
 *
 * <p><b>Takeaway:</b> generics (الأنواع العامة) and arrays do not mix; varargs is an array (EJ item 32).
 */
public final class M04GenericVarargs {
    private M04GenericVarargs() {
    }

    @SafeVarargs
    static <T> T[] toArray(T... items) {
        return items;                      // leaks the varargs array: NOT actually safe
    }

    /** BAD: the array created here is an Object[], whatever T is at the call site. */
    public static <T> T[] badPickTwo(T a, T b) {
        return toArray(a, b);
    }

    /** GOOD: a list carries no runtime component type. */
    public static <T> List<T> goodPickTwo(T a, T b) {
        return List.of(a, b);
    }
}
