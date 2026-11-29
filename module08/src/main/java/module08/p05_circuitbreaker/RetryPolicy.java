package module08.p05_circuitbreaker;

import module08.p01_hierarchy.PaymentException;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Retry (إعادة المحاولة) with bounded attempts; only retries exceptions the domain marks retryable. Pairs with the breaker.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code getSuppressed()}: secondary exceptions (e.g. from {@code close()}) attached to the main one.</li>
 * </ul>
 */
public final class RetryPolicy {
    private final int maxAttempts;

    public RetryPolicy(int maxAttempts) {
        if (maxAttempts <= 0) throw new IllegalArgumentException("maxAttempts must be positive");
        this.maxAttempts = maxAttempts;
    }

    public <T> T execute(Supplier<T> action) {
        List<Throwable> failures = new ArrayList<>();
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                return action.get();
            } catch (PaymentException e) {
                failures.add(e);
                if (!e.retryable() || attempt == maxAttempts) {
                    for (int i = 0; i < failures.size() - 1; i++) e.addSuppressed(failures.get(i));
                    throw e;
                }
            }
        }
        throw new IllegalStateException("unreachable");
    }
}
