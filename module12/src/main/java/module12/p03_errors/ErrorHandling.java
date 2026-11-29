package module12.p03_errors;

import java.math.BigDecimal;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

/**
 * exceptionally (recover), handle (map both paths), whenComplete (observe), exceptionallyCompose (recover async).
 * Exceptions propagate (تمرير الشيء أو انتشاره عبر الطبقات أو الخيوط) down the chain wrapped in CompletionException; join() rethrows CompletionException, get() ExecutionException.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code thenApply}: transform the result when it arrives (map).</li>
 *   <li>{@code exceptionally(fn)}: replace a failure with a fallback (بديل احتياطي عند الفشل) value.</li>
 *   <li>{@code handle((result, error) -> ...)}: always runs; sees either the result or the exception.</li>
 *   <li>{@code whenComplete}: side effect (أثر جانبي: تغيير حالة خارج الدالة) on completion; does not change the result.</li>
 *   <li>{@code completedFuture}/{@code failedFuture}: futures that are already done, handy for fallbacks and tests.</li>
 *   <li>Async failures arrive wrapped in {@code CompletionException}/{@code ExecutionException}; use {@code getCause()}.</li>
 *   <li>{@code getCause()}: the original exception; always pass it on when wrapping ({@code new X(msg, cause)}).</li>
 * </ul>
 */
public final class ErrorHandling {
    private ErrorHandling() {
    }

    public static CompletableFuture<BigDecimal> withFallbackRate(CompletableFuture<BigDecimal> live, BigDecimal fallback) {
        return live.exceptionally(ex -> fallback);
    }

    /** handle sees (value, throwable) and must produce a value either way. */
    public static CompletableFuture<String> describe(CompletableFuture<BigDecimal> f) {
        return f.handle((v, ex) -> ex == null ? "ok:" + v : "error:" + unwrap(ex).getClass().getSimpleName());
    }

    /** exceptionallyCompose: try a secondary provider asynchronously. */
    public static CompletableFuture<BigDecimal> primaryThenSecondary(CompletableFuture<BigDecimal> primary, java.util.function.Supplier<CompletableFuture<BigDecimal>> secondary) {
        return primary.exceptionallyCompose(ex -> secondary.get());
    }

    /** whenComplete does not change the outcome; it is for logging/metrics. */
    public static CompletableFuture<BigDecimal> observed(CompletableFuture<BigDecimal> f, java.util.List<String> log) {
        return f.whenComplete((v, ex) -> log.add(ex == null ? "success " + v : "failure " + unwrap(ex).getMessage()));
    }

    /** Stages after a failure are skipped: thenApply never runs, exceptionally at the end catches. */
    public static CompletableFuture<String> skippedStages(CompletableFuture<Integer> start, java.util.List<String> log) {
        return start
                .thenApply(v -> { log.add("stage1"); return v + 1; })
                .thenApply(v -> { log.add("stage2"); return "v=" + v; })
                .exceptionally(ex -> { log.add("recovered"); return "fallback"; });
    }

    /** Exceptions in the chain are wrapped; unwrap for classification. */
    public static Throwable unwrap(Throwable t) {
        while ((t instanceof CompletionException || t instanceof java.util.concurrent.ExecutionException) && t.getCause() != null) t = t.getCause();
        return t;
    }

    /** Create an already-failed future (Java 9+). */
    public static <T> CompletableFuture<T> failed(Throwable t) {
        return CompletableFuture.failedFuture(t);
    }
}
