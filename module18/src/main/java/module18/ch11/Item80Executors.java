package module18.ch11;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Function;

/**
 * Item 80 - Prefer executors, tasks, and streams to threads.
 *
 * <p>Separate the unit of work (Runnable/Callable task) from the execution mechanism (executor service). Executors
 * give pooling, futures with results and exceptions, timeouts (مهلة زمنية قصوى), and orderly shutdown. Choose the executor explicitly:
 * a bounded pool for CPU work; for blocking I/O on <b>Java 21</b>, {@code newVirtualThreadPerTaskExecutor()}
 * (virtual threads (خيوط افتراضية خفيفة تديرها JVM): final in 21, preview in 19/20). ExecutorService is AutoCloseable since Java 19, so
 * try-with-resources waits for completion. The fork-join pool and parallel streams serve divide-and-conquer CPU work.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code newFixedThreadPool} has an unbounded queue; {@code newCachedThreadPool} has unbounded threads; both can exhaust memory under load.</li>
 *   <li>{@code newVirtualThreadPerTaskExecutor()} (Java 21): one virtual thread per task; {@code close()} waits for all tasks.</li>
 *   <li>{@code invokeAll}: run all tasks and wait for all; {@code invokeAny}: first successful result.</li>
 *   <li>Interruption is a polite cancel request; after catching {@code InterruptedException}, restore it with {@code Thread.currentThread().interrupt()}.</li>
 *   <li>Async failures arrive wrapped in {@code CompletionException}/{@code ExecutionException}; use {@code getCause()}.</li>
 *   <li>try-with-resources: closes resources in reverse order; a failure in {@code close()} is added as a suppressed exception (استثناء مكبوت مرفق بالاستثناء الأساسي).</li>
 * </ul>
 */
public final class Item80Executors {
    private Item80Executors() {
    }

    /** Java 17 style: explicit fixed pool, explicit shutdown. */
    public static List<BigDecimal> fetchBalancesPool(List<String> accounts, Function<String, BigDecimal> lookup)
            throws InterruptedException, ExecutionException {
        ExecutorService pool = Executors.newFixedThreadPool(4);
        try {
            List<Callable<BigDecimal>> tasks = new ArrayList<>();
            for (String a : accounts) tasks.add(() -> lookup.apply(a));
            List<BigDecimal> out = new ArrayList<>();
            for (Future<BigDecimal> f : pool.invokeAll(tasks)) out.add(f.get());
            return out;
        } finally {
            pool.shutdown();
        }
    }

    /** Java 21 style: one virtual thread per blocking lookup; close() waits for all tasks. */
    public static List<BigDecimal> fetchBalancesVirtual(List<String> accounts, Function<String, BigDecimal> lookup)
            throws InterruptedException, ExecutionException {
        try (ExecutorService vt = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<BigDecimal>> futures = new ArrayList<>();
            for (String a : accounts) futures.add(vt.submit(() -> lookup.apply(a)));
            List<BigDecimal> out = new ArrayList<>();
            for (Future<BigDecimal> f : futures) out.add(f.get());
            return out;
        }
    }
}
