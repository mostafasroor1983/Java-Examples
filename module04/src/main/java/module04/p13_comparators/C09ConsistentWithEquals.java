package module04.p13_comparators;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Lesson 9 (advanced): sorted collections decide equality with the COMPARATOR, not {@code equals}.
 *
 * <p>{@code TreeSet}, {@code TreeMap}, {@code ConcurrentSkipListSet/Map} never call {@code equals} or
 * {@code hashCode}. If {@code compare(a, b) == 0} they treat {@code a} and {@code b} as the SAME key:
 * {@code add} keeps only the first one, {@code put} overwrites the value. An order is "consistent with equals" when
 * {@code compare(a, b) == 0} exactly when {@code a.equals(b)}.
 * <ul>
 *   <li><b>BAD:</b> a {@code TreeSet<Payment>} ordered by amount silently drops every payment whose amount ties
 *       an existing one. The fix is a tie-breaker on a unique field ({@code id}).</li>
 *   <li><b>{@code BigDecimal}:</b> {@code 2.0} and {@code 2.00} are not {@code equals} (scale differs) but
 *       {@code compareTo} is 0. A HashSet keeps both; a TreeSet keeps one. Normalise the scale
 *       ({@code setScale(2)}) before using amounts as keys.</li>
 *   <li><b>Sometimes it's a feature:</b> a {@code TreeMap} with {@code CASE_INSENSITIVE_ORDER} finds "ACME" when
 *       asked for "acme": a deliberate case-insensitive lookup table.</li>
 * </ul>
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code TreeSet.add}: returns {@code false} when a comparator-equal element is already present.</li>
 *   <li>{@code BigDecimal.compareTo} vs {@code equals}: value only vs value and scale.</li>
 *   <li>{@code BigDecimal.stripTrailingZeros()}/{@code setScale(n)}: normalise before hashing (التجزئة: تحويل المفتاح إلى رقم) or set membership.</li>
 * </ul>
 */
public final class C09ConsistentWithEquals {
    private C09ConsistentWithEquals() {
    }

    /** BAD as a set order: ties on amount mean "duplicate". */
    public static final Comparator<Payment> BY_AMOUNT_ONLY = Comparator.comparing(Payment::amount);

    /** GOOD: the unique id breaks every tie, so only truly identical payments collide. */
    public static final Comparator<Payment> BY_AMOUNT_THEN_ID = BY_AMOUNT_ONLY.thenComparingLong(Payment::id);

    public static TreeSet<Payment> sortedSet(Comparator<Payment> order, Collection<Payment> payments) {
        TreeSet<Payment> set = new TreeSet<>(order);
        set.addAll(payments);
        return set;
    }

    /** Uses equals/hashCode: 2.0 and 2.00 are two elements. */
    public static Set<BigDecimal> hashSetOf(Collection<BigDecimal> amounts) {
        return new HashSet<>(amounts);
    }

    /** Uses compareTo: 2.0 and 2.00 are one element. */
    public static Set<BigDecimal> treeSetOf(Collection<BigDecimal> amounts) {
        return new TreeSet<>(amounts);
    }

    /** Deliberately inconsistent with equals: a case-insensitive lookup table. */
    public static <V> TreeMap<String, V> caseInsensitiveMap() {
        return new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    }
}
