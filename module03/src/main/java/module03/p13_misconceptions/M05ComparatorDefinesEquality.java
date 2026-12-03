package module03.p13_misconceptions;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.TreeSet;

/**
 * Misconception 5: "TreeSet/TreeMap use equals to detect duplicates."
 *
 * <p><b>Why it fails:</b> sorted collections use ONLY the comparator: if {@code compare(a, b) == 0} the second
 * element is treated as a duplicate and dropped. Sorting payments by amount alone silently loses every
 * payment that has the same amount as an earlier one.
 *
 * <p><b>Fix:</b> make the comparator consistent with equals by adding a unique tie-breaker:
 * {@code comparing(Payment::amount).thenComparing(Payment::id)}.
 *
 * <p><b>Takeaway:</b> in a sorted collection, "compares as 0" means "is the same element".
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code Comparator.comparing(f).thenComparing(g)}: sort by {@code f}, break ties with {@code g}.</li>
 * </ul>
 */
public final class M05ComparatorDefinesEquality {
    private M05ComparatorDefinesEquality() {
    }

    public record Payment(String id, BigDecimal amount) {
    }

    /** BAD: two different payments of 100.00 compare as equal. */
    public static TreeSet<Payment> badByAmount() {
        return new TreeSet<>(Comparator.comparing(Payment::amount));
    }

    /** GOOD: ties broken by the unique id. */
    public static TreeSet<Payment> goodByAmount() {
        return new TreeSet<>(Comparator.comparing(Payment::amount).thenComparing(Payment::id));
    }
}
