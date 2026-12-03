package module12.p11_misconceptions;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Function;

/**
 * Misconception 1: "thenApply runs my function asynchronously."
 *
 * <p><b>Why it fails:</b> non-Async stages run on whichever thread completes the previous stage, or on the
 * CALLER's thread if the future is already complete. Put a slow fraud (الاحتيال) check in {@code thenApply} on a cached
 * (already completed) quote and the HTTP request thread does the slow work itself.
 *
 * <p><b>Fix:</b> {@code thenApplyAsync(fn, executor)} for anything slow or blocking, with an executor you own.
 *
 * <p><b>Takeaway:</b> "then" means "after", not "elsewhere".
 */
public final class M01ThenApplyIsNotAsync {
    private M01ThenApplyIsNotAsync() {
    }

    /** BAD: returns the name of the thread that ran the check. */
    public static CompletableFuture<String> badCheck(CompletableFuture<String> quote) {
        return quote.thenApply(q -> Thread.currentThread().getName());
    }

    /** GOOD. */
    public static CompletableFuture<String> goodCheck(CompletableFuture<String> quote, Executor fraudPool) {
        return quote.thenApplyAsync(q -> Thread.currentThread().getName(), fraudPool);
    }

    /** Helper for readers: the same idea for any function. */
    public static <T, R> CompletableFuture<R> offload(CompletableFuture<T> f, Function<T, R> fn, Executor ex) {
        return f.thenApplyAsync(fn, ex);
    }
}
