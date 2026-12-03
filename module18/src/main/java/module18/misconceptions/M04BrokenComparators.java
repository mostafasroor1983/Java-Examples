package module18.misconceptions;

import java.util.Comparator;

/**
 * Misconception 4 (EJ items 14 and 61): "A hand-written comparator is simple."
 *
 * <p><b>Why it fails:</b> two classic bugs:
 * <ul>
 *   <li>{@code (a, b) -> a < b ? -1 : (a == b ? 0 : 1)} on {@code Integer}: {@code ==} compares references, so
 *       two equal amounts above 127 compare as "greater" (1), which breaks sorting and TreeMap lookups.</li>
 *   <li>{@code (a, b) -> a - b}: subtraction overflows. {@code MIN_VALUE - 1} is a huge positive number, so a
 *       large negative adjustment sorts AFTER a positive one.</li>
 * </ul>
 *
 * <p><b>Fix:</b> {@code Integer.compare}, {@code Comparator.naturalOrder()}, {@code Comparator.comparingInt}.
 *
 * <p><b>Takeaway:</b> never write compare logic by hand; use the library's comparators.
 */
public final class M04BrokenComparators {
    private M04BrokenComparators() {
    }

    /** BAD: reference comparison on boxed values. */
    public static final Comparator<Integer> BAD_BOXED = (a, b) -> a < b ? -1 : (a == b ? 0 : 1);

    /** BAD: overflowing subtraction. */
    public static final Comparator<Integer> BAD_SUBTRACTION = (a, b) -> a - b;

    /** GOOD. */
    public static final Comparator<Integer> GOOD = Integer::compare;
}
