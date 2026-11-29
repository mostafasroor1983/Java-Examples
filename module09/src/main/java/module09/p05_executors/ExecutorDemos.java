package module09.p05_executors;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Executors, Callable/Future, invokeAll, graceful shutdown (إيقاف منظم بعد إنهاء العمل الجاري), exceptions inside tasks.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code setScale(n, RoundingMode)}: fix the number of decimals; without a rounding mode (طريقة التقريب) it throws if digits would be lost.</li>
 *   <li>{@code newFixedThreadPool} has an unbounded queue; {@code newCachedThreadPool} has unbounded threads; both can exhaust memory under load.</li>
 *   <li>{@code shutdownNow()}: interrupts running tasks and returns the queued ones.</li>
 *   <li>{@code awaitTermination(t)}: waits for tasks to finish after {@code shutdown()}.</li>
 *   <li>{@code invokeAll}: run all tasks and wait for all; {@code invokeAny}: first successful result.</li>
 *   <li>Interruption is a polite cancel request; after catching {@code InterruptedException}, restore it with {@code Thread.currentThread().interrupt()}.</li>
 *   <li>Async failures arrive wrapped in {@code CompletionException}/{@code ExecutionException}; use {@code getCause()}.</li>
 *   <li>{@code getCause()}: the original exception; always pass it on when wrapping ({@code new X(msg, cause)}).</li>
 * </ul>
 */
public final class ExecutorDemos {
    private ExecutorDemos() {
    }

    /** Fan-out (توزيع العمل على عدة مهام بالتوازي) fee calculations over a fixed pool and collect results in submission order. */
    public static List<BigDecimal> calculateFees(List<BigDecimal> amounts, BigDecimal rate, int threads) throws InterruptedException, ExecutionException {
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            List<Callable<BigDecimal>> tasks = new ArrayList<>();
            for (BigDecimal a : amounts) tasks.add(() -> a.multiply(rate).setScale(2, java.math.RoundingMode.HALF_UP));
            List<Future<BigDecimal>> futures = pool.invokeAll(tasks);
            List<BigDecimal> out = new ArrayList<>();
            for (Future<BigDecimal> f : futures) out.add(f.get());
            return out;
        } finally {
            shutdownGracefully(pool, 5, TimeUnit.SECONDS);
        }
    }

    /** A task exception surfaces as ExecutionException on get(); the pool thread survives. */
    public static Throwable causeOfFailingTask(ExecutorService pool) throws InterruptedException {
        Future<?> f = pool.submit(() -> { throw new IllegalStateException("provider down"); });
        try {
            f.get();
            return null;
        } catch (ExecutionException e) {
            return e.getCause();
        }
    }

    /** BAD: execute() with a throwing Runnable - the exception goes to the thread's handler, Future never sees it. */
    public static void fireAndForgetBad(ExecutorService pool, Runnable r) {
        pool.execute(r);
    }

    /** get with timeout (مهلة زمنية قصوى) + cancel: never block forever on a dependency. */
    public static String withTimeout(ExecutorService pool, Callable<String> slow, long timeoutMs) throws InterruptedException, ExecutionException {
        Future<String> f = pool.submit(slow);
        try {
            return f.get(timeoutMs, TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            f.cancel(true);
            return "TIMEOUT";
        }
    }

    /** The standard shutdown dance. */
    public static boolean shutdownGracefully(ExecutorService pool, long timeout, TimeUnit unit) throws InterruptedException {
        pool.shutdown(); // stop accepting, finish queued
        if (!pool.awaitTermination(timeout, unit)) {
            pool.shutdownNow(); // interrupt running tasks
            return pool.awaitTermination(timeout, unit);
        }
        return true;
    }
}
