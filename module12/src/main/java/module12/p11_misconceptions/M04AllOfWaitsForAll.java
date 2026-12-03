package module12.p11_misconceptions;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Misconception 4: "allOf fails as soon as one future fails."
 *
 * <p><b>Why it fails:</b> {@code allOf} completes only when EVERY future has completed. If the sanctions
 * check fails in 5 ms but the slow credit check takes 30 s, the caller waits 30 s to learn the request is
 * already rejected. (Also: {@code allOf} returns {@code CompletableFuture<Void>}; you still need to
 * {@code join} each future for the values.)
 *
 * <p><b>Fix:</b> fail fast: complete a result future exceptionally as soon as any input fails, and
 * normally when all succeed.
 *
 * <p><b>Takeaway:</b> {@code allOf} = "wait for all"; build fail-fast (فشل سريع: الإبلاغ عن الخطأ فوراً) explicitly.
 */
public final class M04AllOfWaitsForAll {
    private M04AllOfWaitsForAll() {
    }

    /** BAD. */
    public static CompletableFuture<Void> badAll(List<CompletableFuture<?>> checks) {
        return CompletableFuture.allOf(checks.toArray(CompletableFuture[]::new));
    }

    /** GOOD: completes exceptionally on the first failure. */
    public static CompletableFuture<Void> goodAll(List<CompletableFuture<?>> checks) {
        CompletableFuture<Void> result = CompletableFuture.allOf(checks.toArray(CompletableFuture[]::new));
        CompletableFuture<Void> failFast = new CompletableFuture<>();
        for (CompletableFuture<?> c : checks) {
            c.whenComplete((v, ex) -> {
                if (ex != null) {
                    failFast.completeExceptionally(ex);
                }
            });
        }
        result.whenComplete((v, ex) -> {
            if (ex == null) {
                failFast.complete(null);
            }
        });
        return failFast;
    }
}
