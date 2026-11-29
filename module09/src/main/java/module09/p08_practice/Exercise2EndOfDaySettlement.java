package module09.p08_practice;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BrokenBarrierException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

/**
 * Exercise 2 (CyclicBarrier with a barrier action) - end-of-day (نهاية يوم العمل المصرفي حيث تُغلق الأرصدة وتُجرى التسويات) settlement (التسوية: التحويل الفعلي للأموال بين الأطراف) across regions. Reference solution.
 *
 * <p>Each region computes its subtotal in parallel. When ALL regions have arrived at the barrier, the barrier action
 * (run once, by the last arriving thread) aggregates the grand total, before anyone continues. If one region fails or
 * times out, the barrier breaks and every waiting region is released with {@link BrokenBarrierException}, so no
 * partial settlement is published.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code List.copyOf}/{@code Set.copyOf}/{@code Map.copyOf}: immutable (غير قابل للتغيير بعد الإنشاء) copies; reject {@code null}s.</li>
 *   <li>{@code ConcurrentHashMap}: thread-safe (آمن عند الاستخدام من عدة خيوط معاً) map; use {@code compute}/{@code merge}/{@code putIfAbsent} for atomic updates, never get-then-put.</li>
 *   <li>{@code stream.toList()} (Java 16): an unmodifiable list ({@code Collectors.toList()} gives a mutable (قابل للتغيير بعد الإنشاء) one).</li>
 *   <li>{@code reduce(identity, op)}: the identity must be neutral and {@code op} associative (تجميعي: طريقة تجميع العمليات لا تغيّر النتيجة) (required for parallel).</li>
 *   <li>{@code CyclicBarrier}: N threads wait for each other, then all continue; reusable.</li>
 *   <li>{@code newFixedThreadPool} has an unbounded queue; {@code newCachedThreadPool} has unbounded threads; both can exhaust memory under load.</li>
 *   <li>{@code shutdownNow()}: interrupts running tasks and returns the queued ones.</li>
 *   <li>Interruption is a polite cancel request; after catching {@code InterruptedException}, restore it with {@code Thread.currentThread().interrupt()}.</li>
 *   <li>Async failures arrive wrapped in {@code CompletionException}/{@code ExecutionException}; use {@code getCause()}.</li>
 *   <li>{@code getCause()}: the original exception; always pass it on when wrapping ({@code new X(msg, cause)}).</li>
 * </ul>
 */
public final class Exercise2EndOfDaySettlement {
    private Exercise2EndOfDaySettlement() {
    }

    public record Outcome(BigDecimal grandTotal, Map<String, BigDecimal> subtotals) { }

    public static Outcome settle(List<String> regions, Function<String, BigDecimal> subtotalOf, long timeoutMillis)
            throws InterruptedException {
        Map<String, BigDecimal> subtotals = new ConcurrentHashMap<>();
        AtomicReference<BigDecimal> grandTotal = new AtomicReference<>();
        CyclicBarrier barrier = new CyclicBarrier(regions.size(),
                () -> grandTotal.set(subtotals.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add)));
        ExecutorService pool = Executors.newFixedThreadPool(regions.size());
        try {
            List<Future<?>> futures = regions.stream().<Future<?>>map(region -> pool.submit(() -> {
                try {
                    subtotals.put(region, subtotalOf.apply(region));
                } catch (RuntimeException e) {
                    barrier.reset(); // breaks the barrier for everyone already waiting
                    throw e;
                }
                barrier.await(timeoutMillis, TimeUnit.MILLISECONDS);
                return null;
            })).toList();
            for (Future<?> f : futures) {
                try {
                    f.get();
                } catch (java.util.concurrent.ExecutionException e) {
                    Throwable c = e.getCause();
                    if (c instanceof BrokenBarrierException || c instanceof TimeoutException || c instanceof RuntimeException) {
                        throw new IllegalStateException("settlement aborted: not all regions completed", c);
                    }
                    throw new IllegalStateException(c);
                }
            }
            return new Outcome(grandTotal.get(), Map.copyOf(subtotals));
        } finally {
            pool.shutdownNow();
        }
    }
}
