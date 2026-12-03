package module04.p01_basics;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.PriorityBlockingQueue;

/**
 * Simple example 8: {@link PriorityBlockingQueue}, a thread-safe (آمن عند الاستخدام من عدة خيوط معاً) queue that hands out the most important item
 * first (not the oldest).
 *
 * <p>Here urgent payments go before normal ones, and within the same urgency the older one goes first.
 * {@code take()} waits while it is empty. It is unbounded.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code PriorityBlockingQueue}: thread-safe heap (الكومة); {@code take()} blocks while empty; unbounded.</li>
 *   <li>{@code Comparator.comparing(key).thenComparing(...)}: build a comparator from key extractors.</li>
 *   <li>{@code stream.toList()} (Java 16): an unmodifiable list ({@code Collectors.toList()} gives a mutable (قابل للتغيير بعد الإنشاء) one).</li>
 *   <li>Interruption is a polite cancel request; after catching {@code InterruptedException}, restore it with {@code Thread.currentThread().interrupt()}.</li>
 * </ul>
 */
public final class E08PriorityBlockingQueueUrgent {

    public record Job(String id, boolean urgent, long sequence) {
    }

    private final PriorityBlockingQueue<Job> queue = new PriorityBlockingQueue<>(11,
            Comparator.comparing((Job j) -> !j.urgent())   // false (= urgent) sorts first
                    .thenComparingLong(Job::sequence));
    private long sequence;

    public synchronized void submit(String id, boolean urgent) {
        queue.add(new Job(id, urgent, sequence++));    // sequence keeps FIFO order within the same priority
    }

    public String take() throws InterruptedException {
        return queue.take().id();
    }

    public Job take2() throws InterruptedException {
        return queue.take();
    }

    /**
     * Takes everything currently queued, in priority order.
     */
    public List<String> drainInOrder() {
        List<Job> jobs = new ArrayList<>();
        queue.drainTo(jobs);                           // drainTo removes in priority order
        return jobs.stream().map(Job::id).toList();
    }

    public List<Job> drainInOrderList() {
        return queue.stream()
                .toList();
    }
}
