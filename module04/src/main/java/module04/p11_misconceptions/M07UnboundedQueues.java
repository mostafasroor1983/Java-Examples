package module04.p11_misconceptions;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Misconception 7: "A queue between producer and consumer absorbs bursts, so the default one is fine."
 *
 * <p><b>Reality:</b> {@code new LinkedBlockingQueue<>()} has a capacity of {@code Integer.MAX_VALUE}, and so do
 * the queues behind {@code Executors.newFixedThreadPool} and Spring's {@code ThreadPoolTaskExecutor} (default
 * {@code queueCapacity}). When producers are faster than consumers (a slow downstream (الخدمة التالية التي نستدعيها), a GC pause, a retry (إعادة المحاولة) storm)
 * nothing pushes back: latency (زمن الاستجابة) grows without limit, memory fills, and the service dies with OutOfMemoryError,
 * losing every queued payment at once. Also: {@code offer()} returns {@code false} when a bounded queue is full;
 * ignoring that return value silently drops work.
 *
 * <p><b>Fix:</b> bound every queue, use {@code offer(timeout)}, and turn "full" into an explicit signal
 * (HTTP 429/503, a retry-after, a metric, caller-runs). Size the bound from the latency budget:
 * capacity = consumer throughput (الإنتاجية: عدد العمليات في وحدة الزمن) x maximum acceptable queueing delay.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code BlockingQueue}: {@code put()} blocks when full, {@code take()} blocks when empty, which gives natural backpressure (ضغط عكسي: إبطاء المنتج عندما يتأخر المستهلك).</li>
 *   <li>{@code incrementAndGet()} etc.: atomic {@code ++}/{@code --}/{@code +=} on Atomic* types.</li>
 *   <li>Interruption is a polite cancel request; after catching {@code InterruptedException}, restore it with {@code Thread.currentThread().interrupt()}.</li>
 * </ul>
 */
public final class M07UnboundedQueues {
    private M07UnboundedQueues() {
    }

    public enum Admission { ACCEPTED, REJECTED_BUSY }

    /** BAD: always "accepts", so overload is invisible until the JVM runs out of memory. */
    public static final class BadIntake {
        private final BlockingQueue<String> queue = new LinkedBlockingQueue<>(); // capacity = Integer.MAX_VALUE

        public Admission submit(String paymentId) {
            queue.offer(paymentId);                    // never false here, so callers never slow down
            return Admission.ACCEPTED;
        }

        public int queued() {
            return queue.size();
        }

        public int remainingCapacity() {
            return queue.remainingCapacity();
        }
    }

    /** GOOD: bounded, waits briefly, then rejects explicitly and counts it. */
    public static final class GoodIntake {
        private final BlockingQueue<String> queue;
        private final long offerTimeoutMillis;
        private final AtomicLong rejected = new AtomicLong();

        public GoodIntake(int capacity, long offerTimeoutMillis) {
            this.queue = new ArrayBlockingQueue<>(capacity);
            this.offerTimeoutMillis = offerTimeoutMillis;
        }

        public Admission submit(String paymentId) throws InterruptedException {
            if (queue.offer(paymentId, offerTimeoutMillis, TimeUnit.MILLISECONDS)) {
                return Admission.ACCEPTED;
            }
            rejected.incrementAndGet();               // alert on this metric
            return Admission.REJECTED_BUSY;           // map to 429/503 with Retry-After at the edge
        }

        public String take() throws InterruptedException {
            return queue.take();
        }

        public int queued() {
            return queue.size();
        }

        public long rejected() {
            return rejected.get();
        }
    }
}
