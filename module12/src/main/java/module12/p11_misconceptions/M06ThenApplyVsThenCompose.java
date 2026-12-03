package module12.p11_misconceptions;

import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

/**
 * Misconception 6: "thenApply and thenCompose are interchangeable."
 *
 * <p><b>Why it fails:</b> if the function itself returns a future, {@code thenApply} gives you a
 * {@code CompletableFuture<CompletableFuture<T>>}. The OUTER future completes as soon as the inner one is
 * created, not when it finishes: callers that wait on the outer one think the payment is done while it is
 * still running, and an inner failure is not seen.
 *
 * <p><b>Fix:</b> {@code thenCompose} (flatMap for futures): the result completes when the inner future does.
 *
 * <p><b>Takeaway:</b> function returns a value → {@code thenApply}; returns a future → {@code thenCompose}.
 */
public final class M06ThenApplyVsThenCompose {
    private M06ThenApplyVsThenCompose() {
    }

    /** BAD: nested future. */
    public static CompletableFuture<CompletableFuture<String>> badPay(
            CompletableFuture<String> account, Function<String, CompletableFuture<String>> charge) {
        return account.thenApply(charge);
    }

    /** GOOD: flat. */
    public static CompletableFuture<String> goodPay(
            CompletableFuture<String> account, Function<String, CompletableFuture<String>> charge) {
        return account.thenCompose(charge);
    }
}
