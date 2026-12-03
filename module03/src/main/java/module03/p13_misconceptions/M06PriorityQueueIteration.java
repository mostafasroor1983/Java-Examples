package module03.p13_misconceptions;

import java.util.ArrayList;
import java.util.List;
import java.util.PriorityQueue;

/**
 * Misconception 6: "Iterating a PriorityQueue gives elements in priority order."
 *
 * <p><b>Why it fails:</b> a {@code PriorityQueue} is a binary heap (الكومة) stored in an array. Only the head is
 * guaranteed to be the smallest; the rest of the array is "partially ordered". A for-each loop, {@code toString}
 * or {@code stream()} walks the array, not the priority order.
 *
 * <p><b>Fix:</b> {@code poll()} repeatedly (destructive), or copy and sort if you need a sorted view.
 *
 * <p><b>Takeaway:</b> a heap answers "what is next?" fast; it is not a sorted list.
 */
public final class M06PriorityQueueIteration {
    private M06PriorityQueueIteration() {
    }

    /** BAD: iteration order is the internal heap layout. */
    public static List<Integer> badInPriorityOrder(List<Integer> priorities) {
        PriorityQueue<Integer> pq = new PriorityQueue<>(priorities);
        return new ArrayList<>(pq);
    }

    /** GOOD: poll returns the smallest each time. */
    public static List<Integer> goodInPriorityOrder(List<Integer> priorities) {
        PriorityQueue<Integer> pq = new PriorityQueue<>(priorities);
        List<Integer> out = new ArrayList<>();
        while (!pq.isEmpty()) {
            out.add(pq.poll());
        }
        return out;
    }
}
