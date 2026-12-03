package module04.p13_comparators;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.TreeMap;
import java.util.function.BinaryOperator;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Lesson 11 (advanced): comparators with streams and collectors, stable sorting, top-N, and expensive keys.
 *
 * <ul>
 *   <li><b>Stable sort.</b> {@code List.sort} and {@code Stream.sorted} (on an ordered stream) keep tied elements
 *       in their existing order. So "sort by time, then sort by merchant (التاجر)" gives merchant groups that are still in
 *       time order: the same result as {@code comparing(merchant).thenComparing(time)}.</li>
 *   <li><b>Collectors.</b> {@code BinaryOperator.maxBy(cmp)} with {@code toMap} gives "largest payment per merchant"
 *       without the {@code Optional} that {@code groupingBy(..., maxBy(cmp))} wraps every value in.
 *       {@code groupingBy(key, () -> new TreeMap<>(cmp), ...)} gives groups in a chosen key order.</li>
 *   <li><b>Top-N.</b> {@code sorted().limit(n)} sorts everything: O(m log m). A size-n min-heap keeps only the n
 *       best seen so far: O(m log n) time, O(n) memory, and it works on a stream you can't hold in memory.</li>
 *   <li><b>Expensive keys.</b> {@code comparing(fn)} calls {@code fn} twice per comparison, about 2·m·log m calls.
 *       If {@code fn} is costly (a DB lookup, FX conversion, regex), compute each key once into a map first.</li>
 * </ul>
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code BinaryOperator.maxBy(cmp)}/{@code minBy}: a merge function that keeps the larger/smaller.</li>
 *   <li>{@code Collectors.toMap(key, value, merge)}: one entry per key, merging collisions (تصادم: مفتاحان في الخانة نفسها).</li>
 *   <li>{@code Collectors.groupingBy(key, mapFactory, downstream)}: choose the map type, e.g. a sorted TreeMap.</li>
 *   <li>{@code PriorityQueue}: as a bounded min-heap for top-N ({@code offer}, then {@code poll} the smallest when over n).</li>
 * </ul>
 */
public final class C11StreamsStabilityTopN {
    private C11StreamsStabilityTopN() {
    }

    public static final Comparator<Payment> BY_AMOUNT = Comparator.comparing(Payment::amount);

    /** Two stable sorts, secondary key first: same result as one chained comparator. */
    public static List<Payment> byMerchantThenTimeUsingTwoSorts(Collection<Payment> payments) {
        List<Payment> list = new ArrayList<>(payments);
        list.sort(Comparator.comparing(Payment::createdAt));   // secondary key first
        list.sort(Comparator.comparing(Payment::merchant));    // primary key last; ties keep time order
        return list;
    }

    public static List<Payment> byMerchantThenTimeChained(Collection<Payment> payments) {
        return payments.stream()
                .sorted(Comparator.comparing(Payment::merchant).thenComparing(Payment::createdAt))
                .toList();
    }

    /** Largest payment per merchant, no Optionals. */
    public static Map<String, Payment> largestPerMerchant(Collection<Payment> payments) {
        return payments.stream().collect(Collectors.toMap(
                Payment::merchant, Function.identity(), BinaryOperator.maxBy(BY_AMOUNT)));
    }

    /** Total per merchant, merchants listed case-insensitively A→Z. */
    public static TreeMap<String, BigDecimal> totalsByMerchantSorted(Collection<Payment> payments) {
        return payments.stream().collect(Collectors.groupingBy(
                Payment::merchant,
                () -> new TreeMap<>(String.CASE_INSENSITIVE_ORDER.thenComparing(Comparator.naturalOrder())),
                Collectors.reducing(BigDecimal.ZERO, Payment::amount, BigDecimal::add)));
    }

    /** Simple top-N: sorts everything. */
    public static List<Payment> topNBySorting(Collection<Payment> payments, int n) {
        return payments.stream()
                .sorted(BY_AMOUNT.reversed().thenComparingLong(Payment::id))
                .limit(n)
                .toList();
    }

    /** Scalable (قابلية التوسع مع زيادة الحمل) top-N: a min-heap holding the n best so far; the smallest of them is evicted first. */
    public static List<Payment> topNWithHeap(Iterable<Payment> payments, int n) {
        Comparator<Payment> best = BY_AMOUNT.reversed().thenComparingLong(Payment::id);   // "better" sorts first
        PriorityQueue<Payment> heap = new PriorityQueue<>(best.reversed());               // head = worst kept
        for (Payment p : payments) {
            heap.offer(p);
            if (heap.size() > n) {
                heap.poll();
            }
        }
        List<Payment> result = new ArrayList<>(heap);
        result.sort(best);
        return result;
    }

    /** Calls the key function about 2·m·log m times. */
    public static <K extends Comparable<? super K>> List<Payment> sortByKeyDirect(
            Collection<Payment> payments, Function<Payment, K> expensiveKey) {
        return payments.stream().sorted(Comparator.comparing(expensiveKey)).toList();
    }

    /** Calls the key function exactly once per payment. */
    public static <K extends Comparable<? super K>> List<Payment> sortByKeyCached(
            Collection<Payment> payments, Function<Payment, K> expensiveKey) {
        Map<Payment, K> keys = new HashMap<>();
        for (Payment p : payments) {
            keys.put(p, expensiveKey.apply(p));
        }
        return payments.stream().sorted(Comparator.comparing(keys::get)).toList();
    }
}
