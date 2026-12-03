package module12.p11_misconceptions;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeoutException;

/**
 * Misconception 2: "In exceptionally/handle I receive the exception that was thrown."
 *
 * <p><b>Why it fails:</b> once an exception crosses a dependent stage it is wrapped in
 * {@code CompletionException}. A handler that checks {@code ex instanceof TimeoutException} never matches, so
 * timeouts (مهلة زمنية قصوى) are reported as "unknown error" and not retried (إعادة المحاولة). ({@code join()} also throws
 * {@code CompletionException}; {@code get()} throws {@code ExecutionException}.)
 *
 * <p><b>Fix:</b> unwrap first: while the throwable is a {@code CompletionException} or
 * {@code ExecutionException} with a cause, take the cause.
 *
 * <p><b>Takeaway:</b> always classify the CAUSE, never the wrapper.
 */
public final class M02WrappedExceptions {
    private M02WrappedExceptions() {
    }

    public static CompletableFuture<String> fxCall() {
        return CompletableFuture.failedFuture(new TimeoutException("fx provider"));
    }

    /** BAD: checks the wrapper. */
    public static CompletableFuture<String> badClassify() {
        return fxCall().thenApply(r -> "rate " + r)
                .exceptionally(ex -> ex instanceof TimeoutException ? "RETRY" : "UNKNOWN");
    }

    /** GOOD. */
    public static CompletableFuture<String> goodClassify() {
        return fxCall().thenApply(r -> "rate " + r)
                .exceptionally(ex -> unwrap(ex) instanceof TimeoutException ? "RETRY" : "UNKNOWN");
    }

    public static Throwable unwrap(Throwable t) {
        while ((t instanceof CompletionException || t instanceof ExecutionException) && t.getCause() != null) {
            t = t.getCause();
        }
        return t;
    }
}
