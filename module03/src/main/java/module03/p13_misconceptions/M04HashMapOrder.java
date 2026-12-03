package module03.p13_misconceptions;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Misconception 4: "HashMap returns entries in the order I put them in."
 *
 * <p><b>Why it fails:</b> {@code HashMap} iterates bucket (خانة في جدول التجزئة) by bucket, i.e. by hash, not by insertion. The order
 * can also change after a resize or a JDK upgrade. A statement built from a {@code HashMap} prints lines in a
 * different order than they happened, and a test that "worked" breaks on another machine.
 *
 * <p><b>Fix:</b> {@code LinkedHashMap} for insertion order, {@code TreeMap} for sorted order.
 *
 * <p><b>Takeaway:</b> if order matters, choose a collection that promises it.
 */
public final class M04HashMapOrder {
    private M04HashMapOrder() {
    }

    /** BAD: iteration order is the hash order. */
    public static List<String> badStatementOrder(List<String> postingsInTimeOrder) {
        Map<String, Integer> m = new HashMap<>();
        for (String p : postingsInTimeOrder) {
            m.put(p, 1);
        }
        return new ArrayList<>(m.keySet());
    }

    /** GOOD: insertion order is part of LinkedHashMap's contract (عقد: ما تضمنه الدالة للمستدعي). */
    public static List<String> goodStatementOrder(List<String> postingsInTimeOrder) {
        Map<String, Integer> m = new LinkedHashMap<>();
        for (String p : postingsInTimeOrder) {
            m.put(p, 1);
        }
        return new ArrayList<>(m.keySet());
    }
}
