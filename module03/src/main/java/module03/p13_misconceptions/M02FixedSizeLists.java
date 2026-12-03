package module03.p13_misconceptions;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Misconception 2: "Arrays.asList and List.of give me a normal list."
 *
 * <p><b>Why it fails:</b>
 * <ul>
 *   <li>{@code List.of(...)} is fully immutable (غير قابل للتغيير بعد الإنشاء): {@code add}, {@code set} and {@code remove} throw.</li>
 *   <li>{@code Arrays.asList(array)} is a fixed-size VIEW of the array: {@code add} throws, but {@code set}
 *       writes through to the array (and array changes show up in the list).</li>
 * </ul>
 * Code that "adds a fee line" to a list it received crashes only when the caller happened to pass one of these.
 *
 * <p><b>Fix:</b> if you need to modify, make your own copy: {@code new ArrayList<>(input)}.
 *
 * <p><b>Takeaway:</b> treat lists you receive as read-only; copy before changing.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code Arrays.asList(arr)}: fixed-size, write-through view of {@code arr}.</li>
 *   <li>{@code List.of(...)}: immutable list; rejects nulls.</li>
 * </ul>
 */
public final class M02FixedSizeLists {
    private M02FixedSizeLists() {
    }

    /** BAD: mutates whatever list it was given. */
    public static List<String> badWithFeeLine(List<String> lines) {
        lines.add("FEE");
        return lines;
    }

    /** GOOD: works on its own copy. */
    public static List<String> goodWithFeeLine(List<String> lines) {
        List<String> out = new ArrayList<>(lines);
        out.add("FEE");
        return out;
    }

    /** Shows the write-through view: changing the list changes the array. */
    public static String[] writeThrough(String[] array) {
        Arrays.asList(array).set(0, "CHANGED");
        return array;
    }
}
