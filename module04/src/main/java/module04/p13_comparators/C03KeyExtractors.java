package module04.p13_comparators;

import java.util.Comparator;

/**
 * Lesson 3 (beginner to intermediate): key extractors, "sort BY something".
 *
 * <p>Almost every real comparator is "compare these two objects by one of their properties". The {@code comparing*}
 * factories take a function that pulls that property (the <i>key</i>) out of the object:
 * <ul>
 *   <li>{@code comparing(Payment::amount)}: the key is {@code Comparable} ({@code BigDecimal}, {@code String},
 *       {@code Instant}, an enum).</li>
 *   <li>{@code comparingInt/Long/Double}: the key is a primitive; no boxing (تغليف القيم الأولية في كائنات وفكها) on every comparison.</li>
 *   <li>{@code comparing(key, keyComparator)}: the key has no natural order, or you want a different one
 *       (case-insensitive text, reversed amounts).</li>
 *   <li>A derived key: {@code comparing(p -> p.amount().abs())}. Any function works, as long as it is cheap and
 *       returns the same key for the same object every time.</li>
 * </ul>
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code Comparator.comparing(Function)}: order by a Comparable key.</li>
 *   <li>{@code Comparator.comparingLong(ToLongFunction)}: order by a primitive key without boxing.</li>
 *   <li>{@code Comparator.comparing(Function, Comparator)}: order by a key using the given key order.</li>
 *   <li>{@code String.CASE_INSENSITIVE_ORDER}: ignores case ("acme" ties with "ACME").</li>
 * </ul>
 */
public final class C03KeyExtractors {
    private C03KeyExtractors() {
    }

    /** By a Comparable key. BigDecimal compares by value: 10.0 and 10.00 tie. */
    public static final Comparator<Payment> BY_AMOUNT = Comparator.comparing(Payment::amount);

    /** By a primitive key: no Long boxing per comparison. */
    public static final Comparator<Payment> BY_ID = Comparator.comparingLong(Payment::id);

    /** By time: Instant is Comparable, oldest first. */
    public static final Comparator<Payment> OLDEST_FIRST = Comparator.comparing(Payment::createdAt);

    /** By a key with a custom key order: merchant (التاجر) names ignoring case. */
    public static final Comparator<Payment> BY_MERCHANT_IGNORING_CASE =
            Comparator.comparing(Payment::merchant, String.CASE_INSENSITIVE_ORDER);

    /** By a derived key: size of the money movement, whatever its sign (refunds (استرداد المبلغ للعميل) are negative). */
    public static final Comparator<Payment> BY_ABSOLUTE_AMOUNT = Comparator.comparing(p -> p.amount().abs());
}
