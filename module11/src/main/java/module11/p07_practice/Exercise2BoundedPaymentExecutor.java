package module11.p07_practice;

import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.RejectedExecutionHandler;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Exercise 2 (ThreadPoolExecutor configuration + custom RejectedExecutionHandler) - payment executor that never
 * silently drops work. Reference solution.
 *
 * <p>Bounded queue (no OOM), named threads (readable thread dumps), and a rejection handler that RECORDS the rejected
 * payment id for later retry (إعادة المحاولة) instead of throwing away the task or blocking the caller. Shutdown is graceful and returns
 * anything still queued, so no payment disappears.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code instanceof Type t} (Java 16): tests and casts in one step; {@code t} is only in scope where the test is true.</li>
 *   <li>{@code List.copyOf}/{@code Set.copyOf}/{@code Map.copyOf}: immutable (غير قابل للتغيير بعد الإنشاء) copies; reject {@code null}s.</li>
 *   <li>{@code List.of}/{@code Set.of}/{@code Map.of}: immutable; no {@code null}s; {@code Set.of}/{@code Map.of} reject duplicates and have no fixed order.</li>
 *   <li>{@code BlockingQueue}: {@code put()} blocks when full, {@code take()} blocks when empty, which gives natural backpressure (ضغط عكسي: إبطاء المنتج عندما يتأخر المستهلك).</li>
 *   <li>{@code CopyOnWriteArrayList}: every write copies the array; reads never lock and never throw ConcurrentModificationException.</li>
 *   <li>{@code stream.toList()} (Java 16): an unmodifiable list ({@code Collectors.toList()} gives a mutable (قابل للتغيير بعد الإنشاء) one).</li>
 *   <li>{@code incrementAndGet()} etc.: atomic {@code ++}/{@code --}/{@code +=} on Atomic* types.</li>
 *   <li>{@code ThreadPoolExecutor}: core/max threads, a bounded queue and a rejection policy for overload.</li>
 *   <li>{@code shutdownNow()}: interrupts running tasks and returns the queued ones.</li>
 *   <li>{@code awaitTermination(t)}: waits for tasks to finish after {@code shutdown()}.</li>
 * </ul>
 */
public final class Exercise2BoundedPaymentExecutor implements AutoCloseable {
    /** A unit of work that knows which payment it belongs to. */
    public record PaymentTask(String paymentId, Runnable work) implements Runnable {
        public void run() {
            work.run();
        }
    }

    private final List<String> rejected = new CopyOnWriteArrayList<>();
    private final ThreadPoolExecutor pool;

    public Exercise2BoundedPaymentExecutor(int threads, int queueCapacity) {
        AtomicInteger n = new AtomicInteger();
        ThreadFactory named = r -> {
            Thread t = new Thread(r, "payment-worker-" + n.incrementAndGet());
            t.setDaemon(true);
            return t;
        };
        RejectedExecutionHandler recordForRetry = (r, executor) -> {
            if (r instanceof PaymentTask p) rejected.add(p.paymentId());
            else throw new java.util.concurrent.RejectedExecutionException("unknown task type");
        };
        this.pool = new ThreadPoolExecutor(threads, threads, 0, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(queueCapacity), named, recordForRetry);
    }

    public void submit(String paymentId, Runnable work) {
        pool.execute(new PaymentTask(paymentId, work));
    }

    public List<String> rejectedPaymentIds() {
        return List.copyOf(rejected);
    }

    /** Stops accepting work, waits for running tasks, and returns ids of tasks that never started. */
    public List<String> shutdownGracefully(long timeoutMillis) throws InterruptedException {
        pool.shutdown();
        if (!pool.awaitTermination(timeoutMillis, TimeUnit.MILLISECONDS)) {
            return pool.shutdownNow().stream().map(r -> ((PaymentTask) r).paymentId()).toList();
        }
        return List.of();
    }

    @Override
    public void close() {
        pool.shutdownNow();
    }
}
