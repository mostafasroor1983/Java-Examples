package module04.p13_comparators;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.TreeSet;

/**
 * Lesson 1 (beginner): {@link Comparable}, the type's own "natural order".
 *
 * <p>A class implements {@code Comparable<T>} when there is ONE obvious order for it (numbers, dates, ids).
 * {@code a.compareTo(b)} returns a <b>negative</b> number if {@code a} comes first, <b>zero</b> if they are equal
 * in order, and a <b>positive</b> number if {@code a} comes after. Only the sign matters: {@code "c".compareTo("a")}
 * is {@code 2}, not {@code 1}, so never test {@code compareTo(...) == -1}.
 *
 * <p>Natural order is what {@code Collections.sort(list)}, {@code list.sort(null)}, {@code TreeSet}, {@code TreeMap}
 * and {@code stream().sorted()} use when you give them no comparator.
 *
 * <p>Surprises of {@code String}'s natural order: it compares UTF-16 char codes, so every upper-case letter comes
 * before every lower-case one ({@code "Zeta" < "alpha"}), and digits compare as text ({@code "10" < "9"}).
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code Comparable<T>.compareTo(T)}: the natural order; sign of the result is the answer.</li>
 *   <li>{@code Long.compare(a, b)}/{@code Integer.compare}: overflow-safe primitive comparison; use instead of {@code a - b}.</li>
 *   <li>{@code Collections.sort(list)}: sorts in place by natural order (stable, O(n log n)).</li>
 *   <li>{@code TreeSet}: sorted set; uses {@code compareTo}, not {@code equals}, to detect duplicates.</li>
 * </ul>
 */
public final class C01ComparableNaturalOrder {
    private C01ComparableNaturalOrder() {
    }

    /** An account id with an obvious natural order: by number. */
    public record AccountId(long value) implements Comparable<AccountId> {
        @Override
        public int compareTo(AccountId other) {
            return Long.compare(value, other.value);    // never (int) (value - other.value): overflow (تجاوز السعة الرقمية)
        }
    }

    /** Copies, then sorts by natural order. The caller's collection is untouched. */
    public static <T extends Comparable<? super T>> List<T> sortedCopy(Collection<T> items) {
        List<T> copy = new ArrayList<>(items);
        Collections.sort(copy);
        return copy;
    }

    /** Reads a compareTo result the right way: by sign only. */
    public static String describe(int compareResult) {
        if (compareResult < 0) {
            return "before";
        }
        return compareResult == 0 ? "same position" : "after";
    }

    /** A TreeSet keeps its elements sorted by natural order at all times. */
    public static TreeSet<AccountId> sortedIds(Collection<AccountId> ids) {
        return new TreeSet<>(ids);
    }
}
