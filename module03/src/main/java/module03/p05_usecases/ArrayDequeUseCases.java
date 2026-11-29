package module03.p05_usecases;

import java.io.SequenceInputStream;
import java.util.*;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * {@link ArrayDeque}: the default stack and queue (faster than {@code LinkedList}; never use {@code Stack}).
 *
 * <ol>
 *   <li><b>FIFO queue</b>: process payment requests in arrival order; a failed request goes to the back once.</li>
 *   <li><b>LIFO stack</b>: undo the most recent cart actions first.</li>
 *   <li><b>Advanced - monotonic deque (طابور ثنائي رتيب)</b>: the highest price in every sliding window (نافذة منزلقة تتحرك مع الزمن) of K ticks in O(n) total,
 *   instead of O(n * K) by rescanning each window.
 *   متقدم - الطابور ذو الرتابة الأحادية (monotonic (رتيب: لا يرجع للخلف) deque)
 *   : أعلى سعر في كل نافذة منزلقة بطول K من النبضات (ticks) بزمن إجمالي O(n)، بدلاً من O(n * K) الناتج عن إعادة مسح كل نافذة.</li>
 *   <li><b>Advanced - breadth-first search</b>: AML fund tracing, every account reachable from a source within
 *   N transfer hops. The deque is the BFS frontier.
 *   متقدم - البحث بالعرض أولاً (BFS): تتبّع الأموال لمكافحة غسل الأموال (AML)،
 *   أي كل حساب يمكن الوصول إليه من حساب مصدر ضمن N قفزة تحويل (transfer hops). يمثّل الطابور الثنائي (deque) جبهة البحث في BFS (BFS frontier).
 *   </li>
 * </ol>
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code offerLast}/{@code pollFirst}: queue (FIFO); return false/{@code null} instead of throwing.</li>
 *   <li>{@code push}/{@code poll}: stack (LIFO) at the head; {@code poll} returns {@code null} when empty, {@code pop} would throw.</li>
 *   <li>{@code peekFirst}/{@code peekLast}: look at either end without removing.</li>
 *   <li>{@code computeIfAbsent(k, x -> new ArrayList<>()).add(v)}: the one-line multimap idiom.</li>
 *   <li>{@code putIfAbsent(k, v)}: returns the previous value; {@code null} means it was absent (doubles as a visited check).</li>
 *   <li>{@code getOrDefault(k, List.of())}: avoids null checks for missing keys.</li>
 *   <li>{@code Collectors.groupingBy(key, Collectors.mapping(f, toList()))}: group and transform values in one step.</li>
 * </ul>
 */
public final class ArrayDequeUseCases {
    private ArrayDequeUseCases() {
    }

    public record TransferEdge(String from, String to) {
    }

    /**
     * Use case 1: process requests first-in first-out. A request rejected by {@code processor} is re-queued at the
     * tail once (a simple retry (إعادة المحاولة)); if it fails again it is reported as failed.
     *
     * @return requests in the order they were successfully processed
     */
    public static List<String> processInArrivalOrder(List<String> requests, Predicate<String> processor,
                                                     List<String> failedOut) {
        Deque<String> queue = new ArrayDeque<>(requests);
        Deque<String> retried = new ArrayDeque<>();
        List<String> done = new ArrayList<>();
        while (!queue.isEmpty()) {
            String request = queue.pollFirst();       // take from the head
            if (processor.test(request)) {
                done.add(request);
            } else if (!retried.contains(request)) {
                retried.add(request);
                queue.offerLast(request);              // back of the line, one retry
            } else {
                failedOut.add(request);
            }
        }
        return done;
    }

    /**
     * Use case 2: an undo stack. The last action done is the first one undone.
     */
    public static final class CartHistory {
        private final Deque<String> actions = new ArrayDeque<>();

        public void perform(String action) {
            actions.push(action);                      // push = addFirst
        }

        /**
         * @return the action that was undone, or {@code null} if there is nothing to undo
         */
        public String undo() {
            return actions.poll();                     // poll = pollFirst, null when empty (pop would throw)
        }

        public int size() {
            return actions.size();
        }
    }

    /**
     * Use case 3: maximum price of each window of {@code k} consecutive ticks.
     *
     * <p>The deque holds <em>indexes</em> whose prices are strictly decreasing from head to tail.
     * A new price removes every smaller price from the tail (they can never be a maximum again);
     * the head leaves when it falls out o the window.
     * Each index enters and leaves once, so the whole run is O(n).
     */
    public static long[] slidingMax(long[] prices, int k) {
        if (k <= 0 || k > prices.length) {
            throw new IllegalArgumentException("k must be in 1.." + prices.length);
        }
        long[] maxima = new long[prices.length - k + 1];
        Deque<Integer> candidates = new ArrayDeque<>();
        for (int i = 0; i < prices.length; i++) {
            while (!candidates.isEmpty() && prices[candidates.peekLast()] <= prices[i]) {
                candidates.pollLast();                 // dominated by the newer, larger-or-equal price
            }
            candidates.offerLast(i);
            if (candidates.peekFirst() <= i - k) {
                candidates.pollFirst();                // head fell out of the window
            }
            if (i >= k - 1) {
                maxima[i - k + 1] = prices[candidates.peekFirst()];
            }
        }
        return maxima;
    }

    /**
     * AML Patterns
     * Use case 4: accounts that received money from {@code source} directly or indirectly within {@code maxHops}
     * transfers (the source itself excluded). Sorted for stable output.
     */
    public static Set<String> reachableWithin(List<TransferEdge> transfers, String source, int maxHops) {
        Map<String, List<String>> outgoing = new HashMap<>();
        for (TransferEdge t : transfers) {
            outgoing.computeIfAbsent(t.from(), a -> new ArrayList<>()).add(t.to());
        }
        Map<String, Integer> hops = new HashMap<>(Map.of(source, 0)); // also the "visited" set: handles cycles
        Deque<String> frontier = new ArrayDeque<>(List.of(source));
        while (!frontier.isEmpty()) {
            String account = frontier.pollFirst();
            int depth = hops.get(account);
            if (depth == maxHops) {
                continue;                              // don't expand beyond the hop limit
            }
            for (String next : outgoing.getOrDefault(account, List.of())) {
                if (hops.putIfAbsent(next, depth + 1) == null) {
                    frontier.offerLast(next);          // FIFO = visit level by level
                }
            }
        }
        Set<String> reached = new TreeSet<>(hops.keySet());
        reached.remove(source);
        return reached;
    }

    public static Set<String> reachableWithin3(List<TransferEdge> transfers, String source, int maxHops) {
        Map<String, List<String>> outgoing = new HashMap<>();
        for (TransferEdge t : transfers) {
            outgoing.computeIfAbsent(t.from(), a -> new ArrayList<>()).add(t.to());
        }

        Map<String, Integer> hops = new HashMap<>(Map.of(source, 0));
        //جبهة البحث أو حدود التتبع (المجموعة الحالية من العقد/الحالات التي يجري فحصها في خطوة معينة)
        Deque<String> frontier = new ArrayDeque<>(List.of(source));
        while (!frontier.isEmpty()) {
            String account = frontier.pollFirst();
            int depth = hops.get(account);
            if (depth == maxHops) {
                continue;                              // don't expand beyond the hop limit
            }

            for (String next : outgoing.getOrDefault(account, List.of())) {
                if (hops.putIfAbsent(next, depth + 1) == null) {
                    frontier.offerLast(next);          // FIFO = visit level by level
                }
            }
        }
        Set<String> reached = new TreeSet<>(hops.keySet());
        reached.remove(source);
        return reached;
    }

    public static Set<String> reachableWithin2(List<TransferEdge> transfers, String source, int maxHops) {
        Map<String, List<String>> transactions = transfers.stream()
                .collect(Collectors.groupingBy(TransferEdge::from,
                        Collectors.mapping(transferEdge -> transferEdge.to(), Collectors.toList())));
        Set<String> results = new HashSet<>();
        Deque<String> stackLifo = new ArrayDeque<>();

        while (maxHops >= 0) {
            String start = stackLifo.isEmpty() ? source : stackLifo.peek();
            List<String> elements = transactions.get(start);
            transactions.remove(start);
            if (Objects.isNull(elements)) return results;
            for (String element : elements) {

                if (maxHops == 0) {
                    stackLifo.poll();
                    maxHops++;
                }

                if (Objects.nonNull(element) && !results.contains(element) && !element.equals(source)) {
                    stackLifo.push(element);
                    results.add(element);
                    maxHops--;
                } else {
                    stackLifo.poll();
                    maxHops++;
                }

            }
        }

        return results;
    }
}
