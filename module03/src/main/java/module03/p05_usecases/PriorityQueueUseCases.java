package module03.p05_usecases;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

/**
 * {@link PriorityQueue}: a binary heap (الكومة), O(log n) offer/poll, always hands out the "smallest" element first.
 *
 * <ol>
 *   <li><b>Process by priority</b>: urgent payments first, then by arrival time.</li>
 *   <li><b>Top-K</b>: the K largest transactions using a min-heap of size K (O(n log K), not a full sort).</li>
 *   <li><b>Advanced - K-way merge (دمج K قوائم مرتبة)</b>: merge K time-sorted regional feeds into one in O(N log K), keeping only
 *   one "head" per feed in the heap.</li>
 *   <li><b>Advanced - running median</b>: median payment amount after every new payment, with two heaps
 *   (max-heap for the lower half, min-heap for the upper half), O(log n) per payment.</li>
 * </ol>
 * Note: iterating a PriorityQueue (or printing it) is NOT in priority order; only {@code poll()} is.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code new PriorityQueue<>(Collections.reverseOrder())}: a max-heap (the default is a min-heap).</li>
 *   <li>{@code Comparator.comparing(a).thenComparingLong(b)}: multi-key ordering.</li>
 *   <li>{@code poll()}/{@code peek()}: the only operations that respect priority; iteration order does not.</li>
 *   <li>{@code Math.floorDiv(a, b)}: division that rounds down (towards negative infinity), unlike {@code /}.</li>
 *   <li>Local {@code record} inside a method (Java 16+): a small helper type visible only there.</li>
 * </ul>
 */
public final class PriorityQueueUseCases {
    private PriorityQueueUseCases() {
    }

    public enum Urgency {URGENT, NORMAL, LOW} // declaration order = priority order

    public record PaymentJob(String id, Urgency urgency, long arrivedAtMillis) {
    }

    public record Transaction(String id, BigDecimal amount) {
    }

    public record FeedEvent(String id, long epochMillis) {
    }

    /**
     * Use case 1: the order in which jobs should be processed (urgency, then oldest first).
     */
    public static List<String> processingOrderOld(List<PaymentJob> jobs) {
        PriorityQueue<PaymentJob> queue = new PriorityQueue<>(
                Comparator.comparing(PaymentJob::urgency).thenComparingLong(PaymentJob::arrivedAtMillis));
        queue.addAll(jobs);
        List<String> order = new ArrayList<>();
        while (!queue.isEmpty()) {
            order.add(queue.poll().id());
        }
        return order;
    }

    public static List<String> processingOrderV2(List<PaymentJob> jobs) {
        Comparator<PaymentJob> comparator = Comparator.comparing(PaymentJob::urgency)
                .thenComparing(PaymentJob::arrivedAtMillis);
        PriorityQueue<PaymentJob> queue = new PriorityQueue<>(comparator);
        queue.addAll(jobs);
        List<String> results = new ArrayList<>();

        // you can't stream over queue and collect as list because iteration isn't ordered
        while (!queue.isEmpty())
            results.add(queue.poll().id);

        return results;
    }

    public static List<String> processingOrder(List<PaymentJob> jobs) {
        Comparator<PaymentJob> comparator = Comparator.comparing(PaymentJob::urgency)
                .thenComparing(PaymentJob::arrivedAtMillis);

        return jobs.stream()
                .sorted(comparator)
                .map(PaymentJob::id)
                .toList();
    }

    /**
     * Use case 2: the {@code k} largest transactions, largest first.
     */
    public static List<Transaction> largestOld(List<Transaction> transactions, int k) {
        if (k <= 0) {
            return List.of();
        }
        Comparator<Transaction> byAmount = Comparator.comparing(Transaction::amount);
        PriorityQueue<Transaction> minHeap = new PriorityQueue<>(byAmount); // smallest of the current top-K on top
        for (Transaction t : transactions) {
            minHeap.offer(t);
            if (minHeap.size() > k) {
                minHeap.poll();                        // evict the smallest, keep the K biggest
            }
        }
        List<Transaction> result = new ArrayList<>(minHeap);
        result.sort(byAmount.reversed());
        return result;
    }

    public static List<Transaction> largest(List<Transaction> transactions, int k) {
        Comparator<Transaction> reversedComparator = Comparator.comparing(Transaction::amount).reversed();
        PriorityQueue<Transaction> pq = new PriorityQueue<>(reversedComparator);
        pq.addAll(transactions);

        List<Transaction> transactionList = new ArrayList<>();
        int index = 0;
        while (!pq.isEmpty() && index < k) {
            transactionList.add(pq.poll());
            index++;
        }

        return transactionList;
    }

    /**
     * Use case 3: merge feeds that are each sorted by time into one sorted list. The heap holds one cursor (مؤشر يحدد موضع الصفحة التالية) per
     * feed (its current head), so it never has more than K entries.
     */
    public static List<FeedEvent> mergeFeedsOld(List<List<FeedEvent>> feeds) {
        record Cursor(int feed, int index, FeedEvent event) {
        }
        PriorityQueue<Cursor> heads = new PriorityQueue<>(
                Comparator.comparingLong((Cursor c) -> c.event().epochMillis()).thenComparingInt(Cursor::feed));
        for (int f = 0; f < feeds.size(); f++) {
            if (!feeds.get(f).isEmpty()) {
                heads.offer(new Cursor(f, 0, feeds.get(f).get(0)));
            }
        }
        List<FeedEvent> merged = new ArrayList<>();
        while (!heads.isEmpty()) {
            Cursor c = heads.poll();                   // earliest head across all feeds
            merged.add(c.event());
            List<FeedEvent> feed = feeds.get(c.feed());
            if (c.index() + 1 < feed.size()) {
                heads.offer(new Cursor(c.feed(), c.index() + 1, feed.get(c.index() + 1))); // advance that feed
            }
        }
        return merged;
    }


    public static List<FeedEvent> mergeFeeds(List<List<FeedEvent>> feeds) {
        return feeds.stream()
                .flatMap(Collection::stream)
                .sorted(Comparator.comparingLong(FeedEvent::epochMillis))
                .toList();
    }

    /**
     * Use case 4: running median of payment amounts in minor units (أصغر وحدة للعملة مثل السنت) (cents). For an even count the median is the
     * average of the two middle values, rounded down to a whole cent.
     */
    public static final class RunningMedian {
        private final PriorityQueue<Long> lower = new PriorityQueue<>(Collections.reverseOrder()); // max-heap
        private final PriorityQueue<Long> upper = new PriorityQueue<>();                          // min-heap

        public void add(long amountCents) {
            if (lower.isEmpty() || amountCents <= lower.peek()) {
                lower.offer(amountCents);
            } else {
                upper.offer(amountCents);
            }
            // rebalance: lower may hold at most one more element than upper
            if (lower.size() > upper.size() + 1) {
                upper.offer(lower.poll());
            } else if (upper.size() > lower.size()) {
                lower.offer(upper.poll());
            }
        }

        public long medianCents() {
            if (lower.isEmpty()) {
                throw new IllegalStateException("no payments yet");
            }
            return lower.size() > upper.size() ? lower.peek() : Math.floorDiv(lower.peek() + upper.peek(), 2);
        }
    }
}
