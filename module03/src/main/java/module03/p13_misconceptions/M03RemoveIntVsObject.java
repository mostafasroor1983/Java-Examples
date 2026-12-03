package module03.p13_misconceptions;

import java.util.ArrayList;
import java.util.List;

/**
 * Misconception 3: "list.remove(x) removes the value x."
 *
 * <p><b>Why it fails:</b> {@code List} has two overloads: {@code remove(int index)} and
 * {@code remove(Object o)}. With a {@code List<Integer>} and an {@code int} argument, Java picks
 * {@code remove(int)} (no boxing (تغليف القيم الأولية في كائنات وفكها) needed), so {@code remove(1)} deletes the element at index 1, not the value 1.
 *
 * <p><b>Fix:</b> box explicitly: {@code remove(Integer.valueOf(x))}, or use {@code removeIf}.
 *
 * <p><b>Takeaway:</b> overload resolution prefers no boxing; be explicit with numeric lists.
 */
public final class M03RemoveIntVsObject {
    private M03RemoveIntVsObject() {
    }

    /** BAD: intends to cancel the payment with id {@code id}, actually removes by position. */
    public static List<Integer> badCancel(List<Integer> ids, int id) {
        List<Integer> copy = new ArrayList<>(ids);
        copy.remove(id);
        return copy;
    }

    /** GOOD. */
    public static List<Integer> goodCancel(List<Integer> ids, int id) {
        List<Integer> copy = new ArrayList<>(ids);
        copy.remove(Integer.valueOf(id));
        return copy;
    }
}
