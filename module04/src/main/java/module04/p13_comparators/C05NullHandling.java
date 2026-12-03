package module04.p13_comparators;

import java.util.Comparator;
import java.util.TreeMap;

/**
 * Lesson 5 (intermediate): nulls.
 *
 * <p>Natural order and {@code comparing(key)} throw {@code NullPointerException} as soon as they meet a null,
 * either a null element or a null key ({@code null.compareTo(...)}). There are two separate places a null can hide:
 * <ul>
 *   <li><b>The element is null</b> (a list with gaps): wrap the whole comparator,
 *       {@code Comparator.nullsLast(BY_ID)}.</li>
 *   <li><b>The key is null</b> (a payment with no reference): wrap the KEY order,
 *       {@code comparing(Payment::reference, nullsLast(naturalOrder()))}. Wrapping the outer comparator would
 *       not help: the payment itself isn't null.</li>
 * </ul>
 *
 * <p>The same applies to sorted maps: a natural-order {@code TreeMap} rejects a null key, but a {@code TreeMap}
 * built with a {@code nullsFirst} comparator accepts it.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code Comparator.nullsFirst(cmp)}/{@code nullsLast(cmp)}: nulls go to one end; non-nulls use {@code cmp}.</li>
 *   <li>{@code Comparator.naturalOrder()}: needed as the inner order when the key is a plain Comparable.</li>
 *   <li>{@code new TreeMap<>(cmp)}: a sorted map that uses {@code cmp} for ordering AND for key lookup.</li>
 * </ul>
 */
public final class C05NullHandling {
    private C05NullHandling() {
    }

    public static final Comparator<Payment> BY_ID = Comparator.comparingLong(Payment::id);

    /** BAD: NPE as soon as one payment has no reference. */
    public static final Comparator<Payment> BY_REFERENCE_UNSAFE = Comparator.comparing(Payment::reference);

    /** GOOD: payments without a reference go last; ties broken by id. */
    public static final Comparator<Payment> BY_REFERENCE_NULLS_LAST = Comparator
            .comparing(Payment::reference, Comparator.nullsLast(Comparator.<String>naturalOrder()))
            .thenComparing(BY_ID);

    /** GOOD: null ELEMENTS first, real payments by id. */
    public static final Comparator<Payment> NULL_ELEMENTS_FIRST = Comparator.nullsFirst(BY_ID);

    /** A sorted map that accepts a null key (for example "unassigned"), placed first. */
    public static <V> TreeMap<String, V> treeMapAllowingNullKey() {
        return new TreeMap<>(Comparator.nullsFirst(Comparator.<String>naturalOrder()));
    }
}
