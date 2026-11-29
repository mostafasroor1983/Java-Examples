package module04.p10_practice;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.PriorityBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Exercise 2 (PriorityBlockingQueue) - payment work queue with priorities. Reference solution.
 *
 * <p>Urgent payments (e.g. before a cut-off) must be processed before normal ones, but WITHIN a priority the order must
 * stay FIFO. {@link PriorityBlockingQueue} alone is not stable (equal priorities come out in arbitrary order), so each
 * task gets a monotonically increasing sequence number as a tie-breaker.
 *
 * <p>Caveat: PriorityBlockingQueue is unbounded. A {@code maxPending} check provides simple back-pressure. The check
 * plus offer is not atomic, so the bound is approximate under heavy concurrency; a strict bound would need a Semaphore.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code PriorityBlockingQueue}: thread-safe (آمن عند الاستخدام من عدة خيوط معاً) heap (الكومة); {@code take()} blocks while empty; unbounded.</li>
 *   <li>{@code incrementAndGet()} etc.: atomic {@code ++}/{@code --}/{@code +=} on Atomic* types.</li>
 *   <li>Interruption is a polite cancel request; after catching {@code InterruptedException}, restore it with {@code Thread.currentThread().interrupt()}.</li>
 * </ul>
 */
public final class Exercise2PaymentWorkQueue {
    public enum Priority { URGENT, NORMAL, BULK } // declaration order = processing order

    public record Task(String paymentId, Priority priority, long sequence) implements Comparable<Task> {
        @Override
        public int compareTo(Task o) {
            int c = priority.compareTo(o.priority);
            return c != 0 ? c : Long.compare(sequence, o.sequence);
        }
    }

    private final PriorityBlockingQueue<Task> queue = new PriorityBlockingQueue<>();
    private final AtomicLong sequence = new AtomicLong();
    private final int maxPending;

    public Exercise2PaymentWorkQueue(int maxPending) {
        if (maxPending < 1) throw new IllegalArgumentException("maxPending must be >= 1");
        this.maxPending = maxPending;
    }

    /** @return false when the queue is full (caller should reject with 503 / retry (إعادة المحاولة) later). */
    public boolean submit(String paymentId, Priority priority) {
        Objects.requireNonNull(paymentId);
        Objects.requireNonNull(priority);
        if (queue.size() >= maxPending) return false;
        return queue.offer(new Task(paymentId, priority, sequence.getAndIncrement()));
    }

    /** Waits up to the timeout (مهلة زمنية قصوى) for the next task; null if none. */
    public Task next(long timeout, TimeUnit unit) throws InterruptedException {
        return queue.poll(timeout, unit);
    }

    public List<Task> drainAll() {
        List<Task> out = new ArrayList<>();
        Task t;
        while ((t = queue.poll()) != null) out.add(t); // poll() respects priority; drainTo would too
        return out;
    }

    public int pending() {
        return queue.size();
    }
}
