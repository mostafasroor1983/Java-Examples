package module04.p13_comparators;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.TreeSet;

/**
 * Lesson 8 (advanced): the comparator contract (عقد: ما تضمنه الدالة للمستدعي), and three comparators that compile but break it.
 *
 * <p>Every sort and sorted collection assumes {@code compare} behaves like a real order:
 * <ol>
 *   <li><b>Antisymmetric:</b> {@code sgn(compare(x, y)) == -sgn(compare(y, x))}; in particular {@code compare(x, x) == 0}.</li>
 *   <li><b>Transitive:</b> {@code x > y} and {@code y > z} imply {@code x > z}.</li>
 *   <li><b>Ties are interchangeable:</b> {@code compare(x, y) == 0} implies {@code sgn(compare(x, z)) == sgn(compare(y, z))}.</li>
 * </ol>
 * Break one and nothing throws at the comparator. Instead, {@code TreeSet}/{@code TreeMap} lose or duplicate
 * elements depending on insertion order, binary search misses, and {@code List.sort} may throw
 * "Comparison method violates its general contract!", only on some inputs and only above ~32 elements.
 *
 * <p>The three classic offenders:
 * <ul>
 *   <li>{@link #SUBTRACTION}: {@code a - b} overflows; {@code MIN_VALUE - 1} is positive.</li>
 *   <li>{@link #BOXED_IDENTITY}: {@code ==} on two {@code Integer}s compares references (outside -128..127).</li>
 *   <li>{@link #WITHIN_TOLERANCE}: "amounts within 5 cents are equal". 0≈4 and 4≈8, but 0 &lt; 8: not transitive.
 *       Tolerance is a matching rule, not an ordering; round to a bucket (خانة في جدول التجزئة) first if you need it in an order.</li>
 * </ul>
 * {@link #violations} checks the contract by brute force on sample values: use it in a unit test for any
 * hand-written comparator.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code Integer.compare}/{@code Long.compare}: the only safe way to compare primitives.</li>
 *   <li>{@code Integer.signum(int)}: -1, 0 or 1; compare signs, never raw values.</li>
 *   <li>{@code Math.floorDiv(a, n)}: bucket a value so that "close" values get the same, comparable key.</li>
 * </ul>
 */
public final class C08ComparatorContract {
    private C08ComparatorContract() {
    }

    /** BAD: overflows for values far apart. */
    public static final Comparator<Integer> SUBTRACTION = (a, b) -> a - b;

    /** BAD: {@code a == b} compares Integer references. */
    @SuppressWarnings("NumberEquality")
    public static final Comparator<Integer> BOXED_IDENTITY = (a, b) -> a < b ? -1 : (a == b ? 0 : 1);

    /** BAD: not transitive. */
    public static final Comparator<Integer> WITHIN_TOLERANCE = (a, b) -> Math.abs(a - b) <= 5 ? 0 : Integer.compare(a, b);

    /** GOOD for all three. */
    public static final Comparator<Integer> SAFE = Integer::compare;

    /** GOOD replacement for the tolerance idea: compare 10-cent buckets, which IS an order. */
    public static final Comparator<Integer> BY_TEN_CENT_BUCKET = Comparator.comparingInt(cents -> Math.floorDiv(cents, 10));

    /** Lists every contract violation among the samples (empty = no violation found). O(n³): keep samples small. */
    public static <T> List<String> violations(Comparator<? super T> cmp, List<T> samples) {
        List<String> found = new ArrayList<>();
        for (T x : samples) {
            for (T y : samples) {
                int xy = Integer.signum(cmp.compare(x, y));
                int yx = Integer.signum(cmp.compare(y, x));
                if (xy != -yx) {
                    found.add("antisymmetry: compare(" + x + ", " + y + ")=" + xy + " but compare(" + y + ", " + x + ")=" + yx);
                }
                for (T z : samples) {
                    int yz = Integer.signum(cmp.compare(y, z));
                    int xz = Integer.signum(cmp.compare(x, z));
                    if (xy > 0 && yz > 0 && xz <= 0) {
                        found.add("transitivity: " + x + " > " + y + " > " + z + " but not " + x + " > " + z);
                    }
                    if (xy == 0 && xz != yz) {
                        found.add("ties: " + x + " == " + y + " but they order differently against " + z);
                    }
                }
            }
        }
        return found;
    }

    /** How many distinct elements a TreeSet keeps: with a broken comparator, it depends on insertion order. */
    public static <T> int treeSetSize(Comparator<? super T> cmp, Collection<T> insertionOrder) {
        TreeSet<T> set = new TreeSet<>(cmp);
        set.addAll(insertionOrder);
        return set.size();
    }
}
