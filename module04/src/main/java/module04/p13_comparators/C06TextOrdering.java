package module04.p13_comparators;

import java.text.Collator;
import java.util.Comparator;
import java.util.Locale;

/**
 * Lesson 6 (intermediate): sorting text the way people expect.
 *
 * <p>{@code String.compareTo} compares UTF-16 char codes. That is fast and consistent with {@code equals}, but it
 * is not what a user expects to see:
 * <ul>
 *   <li><b>Case:</b> {@code "Zeta" < "alpha"}. Fix: {@code String.CASE_INSENSITIVE_ORDER}. It makes "acme" and
 *       "ACME" tie, so add {@code .thenComparing(naturalOrder())} when the order must be total (see lesson 9: a
 *       TreeSet would otherwise drop one of them).</li>
 *   <li><b>Accents and language rules:</b> {@code "éclair"} sorts after {@code "zebra"} because é is U+00E9. Fix:
 *       {@link Collator} for the user's {@link Locale}. Its strength sets what counts as different.</li>
 *   <li><b>Numbers inside text:</b> {@code "INV-10" < "INV-2"}. Fix: a "natural" (alphanumeric) comparator that
 *       compares runs of digits as numbers ({@link #NATURAL}).</li>
 * </ul>
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code String.CASE_INSENSITIVE_ORDER}: case-blind; NOT consistent with equals.</li>
 *   <li>{@code Collator.getInstance(Locale)}: locale-aware text order; {@code setStrength(PRIMARY)} ignores accents and case.</li>
 *   <li>{@code Character.compare(a, b)}: overflow-safe char comparison.</li>
 * </ul>
 */
public final class C06TextOrdering {
    private C06TextOrdering() {
    }

    /** Case-blind, then case-sensitive as the tie-breaker: "ACME" before "acme", both kept. */
    public static final Comparator<String> CASE_INSENSITIVE_TOTAL =
            String.CASE_INSENSITIVE_ORDER.thenComparing(Comparator.naturalOrder());

    /** A new locale-aware comparator. Collator is mutable (قابل للتغيير بعد الإنشاء), so create one per use or keep it effectively immutable (غير قابل للتغيير بعد الإنشاء). */
    public static Comparator<String> forLocale(Locale locale) {
        Collator collator = Collator.getInstance(locale);
        return collator::compare;
    }

    /** Locale order that ignores both accents and case: "eclair", "Éclair" and "éclair" all tie. */
    public static Comparator<String> ignoringAccentsAndCase(Locale locale) {
        Collator collator = Collator.getInstance(locale);
        collator.setStrength(Collator.PRIMARY);
        return collator::compare;
    }

    /** "INV-2" before "INV-10"; digit runs compare as numbers of any length (no overflow (تجاوز السعة الرقمية)). */
    public static final Comparator<String> NATURAL = C06TextOrdering::compareNatural;

    static int compareNatural(String a, String b) {
        int i = 0;
        int j = 0;
        while (i < a.length() && j < b.length()) {
            char ca = a.charAt(i);
            char cb = b.charAt(j);
            if (isDigit(ca) && isDigit(cb)) {
                int startA = i;
                int startB = j;
                while (i < a.length() && isDigit(a.charAt(i))) {
                    i++;
                }
                while (j < b.length() && isDigit(b.charAt(j))) {
                    j++;
                }
                String numA = stripLeadingZeros(a.substring(startA, i));
                String numB = stripLeadingZeros(b.substring(startB, j));
                int byLength = Integer.compare(numA.length(), numB.length());   // more digits = bigger number
                int byValue = byLength != 0 ? byLength : numA.compareTo(numB);  // same length: text order = numeric
                if (byValue != 0) {
                    return byValue;
                }
            } else {
                int byChar = Character.compare(ca, cb);
                if (byChar != 0) {
                    return byChar;
                }
                i++;
                j++;
            }
        }
        int byRemaining = Integer.compare(a.length() - i, b.length() - j);     // a prefix comes first
        return byRemaining != 0 ? byRemaining : a.compareTo(b);                // "007" vs "7": keep it total
    }

    private static boolean isDigit(char c) {
        return c >= '0' && c <= '9';   // ASCII only: Character.isDigit also accepts Arabic-Indic and other digits
    }

    private static String stripLeadingZeros(String digits) {
        int k = 0;
        while (k < digits.length() - 1 && digits.charAt(k) == '0') {
            k++;
        }
        return digits.substring(k);
    }
}
