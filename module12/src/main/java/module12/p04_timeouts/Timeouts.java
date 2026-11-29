package module12.p04_timeouts;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * orTimeout (fail with TimeoutException), completeOnTimeout (default value), and manual cancellation (الإلغاء).
 * Both use a shared single-threaded scheduler internally; do not run work on it.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code exceptionally(fn)}: replace a failure with a fallback (بديل احتياطي عند الفشل) value.</li>
 *   <li>{@code orTimeout(d)} (Java 9): fails with {@code TimeoutException} if not done in time.</li>
 *   <li>{@code completeOnTimeout(v, d)} (Java 9): completes with a default value if not done in time.</li>
 *   <li>Async failures arrive wrapped in {@code CompletionException}/{@code ExecutionException}; use {@code getCause()}.</li>
 *   <li>{@code getCause()}: the original exception; always pass it on when wrapping ({@code new X(msg, cause)}).</li>
 * </ul>
 */
public final class Timeouts {
    private Timeouts() {
    }

    public static CompletableFuture<BigDecimal> failAfter(CompletableFuture<BigDecimal> f, Duration d) {
        return f.orTimeout(d.toMillis(), TimeUnit.MILLISECONDS);
    }

    public static CompletableFuture<BigDecimal> defaultAfter(CompletableFuture<BigDecimal> f, Duration d, BigDecimal fallback) {
        return f.completeOnTimeout(fallback, d.toMillis(), TimeUnit.MILLISECONDS);
    }

    /** Timeout (مهلة زمنية قصوى) + fallback + cancellation of the slow source so it does not keep running for nothing. */
    public static CompletableFuture<BigDecimal> withTimeoutAndCancel(CompletableFuture<BigDecimal> source, Duration d, BigDecimal fallback) {
        // orTimeout returns `this`, so apply it to a copy: otherwise the source is already completed and cancel() is a no-op.
        return source.copy().orTimeout(d.toMillis(), TimeUnit.MILLISECONDS)
                .exceptionally(ex -> {
                    if (ex instanceof TimeoutException || ex.getCause() instanceof TimeoutException) {
                        source.cancel(true);
                        return fallback;
                    }
                    throw new java.util.concurrent.CompletionException(ex);
                });
    }

    public static boolean isTimeout(Throwable t) {
        while (t != null) {
            if (t instanceof TimeoutException) return true;
            t = t.getCause();
        }
        return false;
    }
}
