package module18.ch02;

import java.util.regex.Pattern;

/**
 * Item 6 - Avoid creating unnecessary objects.
 *
 * <p>{@code String.matches} compiles a regex {@link Pattern} on EVERY call; validating millions of IBANs (رقم الحساب المصرفي الدولي) per day that
 * way wastes CPU and allocation. Compile once into a static final constant. Similarly, {@code Long sum} in a loop boxes
 * on each iteration. But do not pool cheap objects "for speed": modern GCs make short-lived objects nearly free, and
 * pools add bugs. Defensive copies (نسخة دفاعية تمنع التعديل من الخارج) (Item 50) are NOT unnecessary objects.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code Pattern.compile}: compile a regex once (as a constant) and reuse it.</li>
 * </ul>
 */
public final class Item06UnnecessaryObjects {
    private static final Pattern IBAN_SHAPE = Pattern.compile("[A-Z]{2}\\d{2}[A-Z0-9]{11,30}");

    private Item06UnnecessaryObjects() {
    }

    /** BAD: compiles the pattern every time. */
    public static boolean looksLikeIbanSlow(String s) {
        return s.matches("[A-Z]{2}\\d{2}[A-Z0-9]{11,30}");
    }

    /** GOOD: reuses the precompiled, immutable (غير قابل للتغيير بعد الإنشاء), thread-safe (آمن عند الاستخدام من عدة خيوط معاً) Pattern. */
    public static boolean looksLikeIban(String s) {
        return IBAN_SHAPE.matcher(s).matches();
    }

    /** BAD: Long accumulator boxes on every +=. */
    public static long sumBoxed(long[] cents) {
        Long sum = 0L;
        for (long c : cents) sum += c;
        return sum;
    }

    public static long sum(long[] cents) {
        long sum = 0;
        for (long c : cents) sum += c;
        return sum;
    }
}
