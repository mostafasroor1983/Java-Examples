package module03.p12_practice;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * Exercise 2 (HashMap + PriorityQueue) - top-K merchants (التاجر) by spend. Reference solution.
 *
 * <p>Aggregate spend per merchant with {@code merge}, then keep a MIN-heap of size K: each merchant is offered, and the
 * smallest is evicted when the heap (الكومة) exceeds K. O(n log k) time and O(k) heap memory instead of sorting all n merchants.
 * Ties are broken by merchant name so the output is deterministic (حتمي: النتيجة والترتيب نفسهما في كل تشغيل) (auditors (التدقيق) compare reports).
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code merge(k, v, BigDecimal::add)}: total per merchant.</li>
 *   <li>{@code Comparator.comparing(a).thenComparing(b, Comparator.reverseOrder())}: ascending, tie-break descending.</li>
 *   <li>Min-heap of size K ({@code PriorityQueue}): keeps the K largest; {@code List.copyOf} returns an immutable (غير قابل للتغيير بعد الإنشاء) result.</li>
 * </ul>
 */
public final class Exercise2TopMerchants {
    private Exercise2TopMerchants() {
    }

    public record Spend(String merchant, BigDecimal amount) { }

    private static final Comparator<Spend> SMALLEST_FIRST =
            Comparator.comparing(Spend::amount).thenComparing(Spend::merchant, Comparator.reverseOrder());

    public static List<Spend> topK(List<Spend> transactions, int k) {
        if (k <= 0) throw new IllegalArgumentException("k must be positive");
        Map<String, BigDecimal> totals = new HashMap<>();
        for (Spend t : transactions) totals.merge(t.merchant(), t.amount(), BigDecimal::add);

        PriorityQueue<Spend> heap = new PriorityQueue<>(k + 1, SMALLEST_FIRST);
        for (var e : totals.entrySet()) {
            heap.offer(new Spend(e.getKey(), e.getValue()));
            if (heap.size() > k) heap.poll(); // evict the current smallest
        }
        List<Spend> result = new ArrayList<>(heap); // PriorityQueue iteration order is NOT sorted
        result.sort(SMALLEST_FIRST.reversed());
        return List.copyOf(result);
    }
}
