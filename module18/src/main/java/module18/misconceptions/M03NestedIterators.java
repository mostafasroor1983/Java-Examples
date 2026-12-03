package module18.misconceptions;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Misconception 3 (EJ item 58): "Nested iterator loops pair every outer element with every inner one."
 *
 * <p><b>Why it fails:</b> calling {@code outer.next()} inside the inner loop advances the OUTER iterator once
 * per inner element. With 3 currencies and 3 venues you get 3 pairs instead of 9 (or a
 * {@code NoSuchElementException} when the sizes differ), and no error when they happen to be equal.
 *
 * <p><b>Fix:</b> nested for-each loops; each loop owns its own iterator.
 *
 * <p><b>Takeaway:</b> prefer for-each; explicit iterators are where off-by-one-loop bugs hide.
 */
public final class M03NestedIterators {
    private M03NestedIterators() {
    }

    /** BAD. */
    public static List<String> badPairs(List<String> currencies, List<String> venues) {
        List<String> out = new ArrayList<>();
        for (Iterator<String> c = currencies.iterator(); c.hasNext(); ) {
            for (Iterator<String> v = venues.iterator(); v.hasNext(); ) {
                out.add(c.next() + "@" + v.next());    // c.next() called in the wrong loop
            }
        }
        return out;
    }

    /** GOOD. */
    public static List<String> goodPairs(List<String> currencies, List<String> venues) {
        List<String> out = new ArrayList<>();
        for (String c : currencies) {
            for (String v : venues) {
                out.add(c + "@" + v);
            }
        }
        return out;
    }
}
