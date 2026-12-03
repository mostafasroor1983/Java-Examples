package module03.p13_misconceptions;

import java.util.ArrayList;
import java.util.List;

/**
 * Misconception 1: "I can remove from a list inside a for-each loop."
 *
 * <p><b>Why it fails:</b> the for-each loop uses an {@code Iterator}. {@code list.remove(...)} changes the list
 * behind the iterator's back; on the next {@code next()} the iterator sees the modification count changed and
 * throws {@code ConcurrentModificationException} (fail-fast (فشل سريع: الإبلاغ عن الخطأ فوراً): stops at once instead of continuing in a broken state). An index loop avoids the exception but
 * silently skips the element after each removal.
 *
 * <p><b>Fix:</b> {@code removeIf(predicate)} (or {@code Iterator.remove()}).
 *
 * <p><b>Takeaway:</b> modify a collection through the iterator (or a bulk method), never beside it.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code removeIf(p)}: removes every element matching {@code p} in one pass; safe and O(n) on ArrayList.</li>
 * </ul>
 */
public final class M01RemoveWhileIterating {
    private M01RemoveWhileIterating() {
    }

    /** BAD: throws ConcurrentModificationException. */
    public static List<Integer> badRemoveRefunds(List<Integer> amounts) {
        List<Integer> copy = new ArrayList<>(amounts);
        for (Integer a : copy) {
            if (a < 0) {
                copy.remove(a);
            }
        }
        return copy;
    }

    /** BAD too: no exception, but skips the element that slides into the removed slot. */
    public static List<Integer> badIndexLoop(List<Integer> amounts) {
        List<Integer> copy = new ArrayList<>(amounts);
        for (int i = 0; i < copy.size(); i++) {
            if (copy.get(i) < 0) {
                copy.remove(i);
            }
        }
        return copy;
    }

    /** GOOD. */
    public static List<Integer> goodRemoveRefunds(List<Integer> amounts) {
        List<Integer> copy = new ArrayList<>(amounts);
        copy.removeIf(a -> a < 0);
        return copy;
    }
}
