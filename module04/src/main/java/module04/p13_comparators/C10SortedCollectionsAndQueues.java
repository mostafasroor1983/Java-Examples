package module04.p13_comparators;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.NavigableMap;
import java.util.PriorityQueue;
import java.util.Queue;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.concurrent.PriorityBlockingQueue;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Lesson 10 (advanced): comparators inside sorted maps and priority queues, including the concurrent ones.
 *
 * <ul>
 *   <li><b>Priority queues are NOT sorted lists.</b> {@code PriorityQueue}/{@code PriorityBlockingQueue} only
 *       guarantee that {@code poll()}/{@code take()} returns the smallest element. Iteration and {@code toString()}
 *       show heap (الكومة) order. Drain with {@code poll()} to see priority order.</li>
 *   <li><b>Priority queues are NOT FIFO for ties.</b> Two tasks with the same priority come out in an unspecified
 *       order. If arrival order matters (it usually does for payments), add a sequence number as the last key.</li>
 *   <li><b>Never mutate a field the comparator reads while the element is inside a TreeSet/TreeMap/heap.</b>
 *       The element stays in its old position, so {@code contains} and {@code remove} can't find it. Remove,
 *       change, re-insert.</li>
 *   <li><b>Concurrent sorted structures take a comparator too:</b> {@code ConcurrentSkipListMap(cmp)} and
 *       {@code PriorityBlockingQueue(capacity, cmp)}. The same contract (عقد: ما تضمنه الدالة للمستدعي) rules apply; a broken comparator corrupts
 *       them under concurrency just like it does single-threaded.</li>
 * </ul>
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code new PriorityQueue<>(cmp)}: min-heap by {@code cmp}; {@code poll()} O(log n), iteration unordered.</li>
 *   <li>{@code new PriorityBlockingQueue<>(capacity, cmp)}: thread-safe (آمن عند الاستخدام من عدة خيوط معاً) unbounded heap; {@code take()} blocks when empty.</li>
 *   <li>{@code new ConcurrentSkipListMap<>(cmp)}: thread-safe sorted map; {@code firstEntry()}, {@code headMap()}.</li>
 *   <li>{@code AtomicLong.getAndIncrement()}: a thread-safe arrival sequence for FIFO tie-breaking.</li>
 * </ul>
 */
public final class C10SortedCollectionsAndQueues {
    private C10SortedCollectionsAndQueues() {
    }

    /** A queued payment instruction; {@code seq} records arrival order. */
    public record Task(String name, int priority, long seq) {
    }

    /** BAD: ties on priority come out in heap order, not arrival order. */
    public static final Comparator<Task> BY_PRIORITY = Comparator.comparingInt(Task::priority);

    /** GOOD: lower number = more urgent; same priority = first come, first served. */
    public static final Comparator<Task> BY_PRIORITY_THEN_ARRIVAL = BY_PRIORITY.thenComparingLong(Task::seq);

    /** Drains a priority queue: the only way to observe priority order. */
    public static <T> List<T> drain(Queue<T> queue) {
        List<T> out = new ArrayList<>();
        for (T next = queue.poll(); next != null; next = queue.poll()) {
            out.add(next);
        }
        return out;
    }

    /** A thread-safe work queue with FIFO tie-breaking. */
    public static final class PaymentWorkQueue {
        private final AtomicLong arrivals = new AtomicLong();
        private final PriorityBlockingQueue<Task> queue = new PriorityBlockingQueue<>(16, BY_PRIORITY_THEN_ARRIVAL);

        public void submit(String name, int priority) {
            queue.add(new Task(name, priority, arrivals.getAndIncrement()));
        }

        public Task take() throws InterruptedException {
            return queue.take();
        }

        public List<String> peekAllInHeapOrder() {
            return queue.stream().map(Task::name).toList();   // NOT priority order
        }
    }

    /** Newest first: a TreeMap-like order book (دفتر الأوامر: أوامر البيع والشراء مرتبة بالسعر) of payment ids by time, thread-safe. */
    public static NavigableMap<Long, String> newestFirstIndex() {
        return new ConcurrentSkipListMap<>(Comparator.reverseOrder());
    }

    /** An account whose risk score (درجة المخاطر المحسوبة للمعاملة) is a sort key and can change. */
    public static final class Account {
        private final String id;
        private int riskScore;

        public Account(String id, int riskScore) {
            this.id = id;
            this.riskScore = riskScore;
        }

        public String id() {
            return id;
        }

        public int riskScore() {
            return riskScore;
        }

        void setRiskScore(int riskScore) {
            this.riskScore = riskScore;
        }

        @Override
        public String toString() {
            return id + "(" + riskScore + ")";
        }
    }

    public static final Comparator<Account> BY_RISK = Comparator.comparingInt(Account::riskScore).thenComparing(Account::id);

    /** BAD: changes the key in place; the set is now silently corrupt. */
    public static void rescoreInPlace(TreeSet<Account> byRisk, Account account, int newScore) {
        account.setRiskScore(newScore);
    }

    /** GOOD: take it out with the OLD key, change it, put it back. */
    public static void rescore(TreeSet<Account> byRisk, Account account, int newScore) {
        if (!byRisk.remove(account)) {
            throw new IllegalArgumentException("not in the set: " + account);
        }
        account.setRiskScore(newScore);
        byRisk.add(account);
    }
}
