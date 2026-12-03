package module06.p12_misconceptions;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Misconception 4: "stream.toList() is a shorter collect(Collectors.toList())."
 *
 * <p><b>Why it fails:</b> {@code Stream.toList()} (Java 16) returns an UNMODIFIABLE list. Code migrated from
 * {@code collect(Collectors.toList())} (which, in practice, returns an {@code ArrayList}) and later calls
 * {@code add} or {@code sort} on the result now throws {@code UnsupportedOperationException}.
 *
 * <p><b>Fix:</b> if the result must be changed, say so: {@code collect(Collectors.toCollection(ArrayList::new))}.
 *
 * <p><b>Takeaway:</b> {@code toList()} is the right default; ask for a mutable (قابل للتغيير بعد الإنشاء) list explicitly when you need one.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code Stream.toList()}: unmodifiable, allows nulls.</li>
 *   <li>{@code Collectors.toCollection(ArrayList::new)}: guaranteed mutable {@code ArrayList}.</li>
 * </ul>
 */
public final class M04ToListIsImmutable {
    private M04ToListIsImmutable() {
    }

    /** BAD: sorts the list returned by toList(). */
    public static List<Integer> badSortedLargeAmounts(List<Integer> amounts) {
        List<Integer> large = amounts.stream().filter(a -> a >= 100).toList();
        large.sort(null);                  // UnsupportedOperationException
        return large;
    }

    /** GOOD. */
    public static List<Integer> goodSortedLargeAmounts(List<Integer> amounts) {
        List<Integer> large = amounts.stream().filter(a -> a >= 100)
                .collect(Collectors.toCollection(ArrayList::new));
        large.sort(null);
        return large;
    }
}
