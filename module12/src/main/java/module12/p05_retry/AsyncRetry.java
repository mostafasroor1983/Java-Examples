package module12.p05_retry;

import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.DoubleSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Non-blocking retry (إعادة المحاولة) for async calls (PSP authorisation, FX quote (عرض سعر صالح لفترة محددة), KYC (اعرف عميلك: التحقق من هوية العميل) lookup).
 *
 * <ul>
 *   <li><b>No thread sleeps</b> during backoff: the next attempt is scheduled with
 *   {@link CompletableFuture#delayedExecutor}, so 10,000 payments in backoff cost zero threads.</li>
 *   <li><b>Exponential backoff (تأخير أُسّي متزايد بين المحاولات) with full jitter (عشوائية في التأخير لمنع تزامن المحاولات)</b>: {@code delay = random(0, min(cap, base x 2^(n-1)))}. Jitter spreads
 *   retries from many clients so a recovering provider is not hit by a synchronized thundering herd (اندفاع جماعي: طلبات كثيرة في اللحظة نفسها).</li>
 *   <li><b>Retry only what is retryable</b> (predicate): never retry a decline or a validation error.</li>
 *   <li><b>Overall deadline (موعد نهائي مطلق لإنهاء العملية)</b>: the caller's SLA (اتفاقية مستوى الخدمة مع العميل) bounds the total time, not just the attempt count.</li>
 * </ul>
 * Safety: retrying a money-moving call requires the SAME idempotency key (مفتاح عدم التكرار: يضمن تنفيذ الطلب مرة واحدة) on every attempt; the supplier must capture it.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code instanceof Type t} (Java 16): tests and casts in one step; {@code t} is only in scope where the test is true.</li>
 *   <li>{@code System.nanoTime()}: a monotonic clock (رتيب: لا يرجع للخلف) for measuring durations, not the time of day.</li>
 *   <li>{@code whenComplete}: side effect (أثر جانبي: تغيير حالة خارج الدالة) on completion; does not change the result.</li>
 *   <li>{@code orTimeout(d)} (Java 9): fails with {@code TimeoutException} if not done in time.</li>
 *   <li>{@code completedFuture}/{@code failedFuture}: futures that are already done, handy for fallbacks (بديل احتياطي عند الفشل) and tests.</li>
 *   <li>Async failures arrive wrapped in {@code CompletionException}/{@code ExecutionException}; use {@code getCause()}.</li>
 *   <li>{@code getCause()}: the original exception; always pass it on when wrapping ({@code new X(msg, cause)}).</li>
 * </ul>
 */
public final class AsyncRetry {
    private final int maxAttempts;
    private final Duration base;
    private final Duration cap;
    private final Duration deadline;
    private final Predicate<Throwable> retryable;
    private final DoubleSupplier random; // injectable for deterministic (حتمي: النتيجة والترتيب نفسهما في كل تشغيل) tests
    private final Executor executor;

    public AsyncRetry(int maxAttempts, Duration base, Duration cap, Duration deadline,
                      Predicate<Throwable> retryable, DoubleSupplier random, Executor executor) {
        if (maxAttempts < 1) throw new IllegalArgumentException("maxAttempts must be >= 1");
        this.maxAttempts = maxAttempts;
        this.base = Objects.requireNonNull(base);
        this.cap = Objects.requireNonNull(cap);
        this.deadline = Objects.requireNonNull(deadline);
        this.retryable = Objects.requireNonNull(retryable);
        this.random = Objects.requireNonNull(random);
        this.executor = Objects.requireNonNull(executor);
    }

    /** Delay before attempt {@code attempt + 1} (attempt is 1-based): full jitter over a capped exponential. */
    long backoffMillis(int attempt) {
        long exp = base.toMillis() * (1L << Math.min(attempt - 1, 30));
        long ceiling = Math.min(cap.toMillis(), exp);
        return (long) (random.getAsDouble() * ceiling);
    }

    public <T> CompletableFuture<T> execute(Supplier<CompletableFuture<T>> call) {
        CompletableFuture<T> result = new CompletableFuture<>();
        long deadlineNanos = System.nanoTime() + deadline.toNanos();
        attempt(call, 1, deadlineNanos, result);
        // overall deadline: completes the result even if an attempt hangs forever
        return result.orTimeout(deadline.toMillis(), TimeUnit.MILLISECONDS);
    }

    private <T> void attempt(Supplier<CompletableFuture<T>> call, int n, long deadlineNanos, CompletableFuture<T> result) {
        if (result.isDone()) return; // timed out or cancelled by the caller: stop retrying
        CompletableFuture<T> f;
        try {
            f = call.get();
        } catch (RuntimeException e) {
            f = CompletableFuture.failedFuture(e); // a supplier that throws synchronously is treated like a failed call
        }
        f.whenComplete((value, error) -> {
            if (error == null) {
                result.complete(value);
                return;
            }
            Throwable cause = error instanceof CompletionException && error.getCause() != null ? error.getCause() : error;
            long delay = backoffMillis(n);
            boolean timeLeft = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(delay) < deadlineNanos;
            if (n >= maxAttempts || !retryable.test(cause) || !timeLeft) {
                result.completeExceptionally(cause);
                return;
            }
            Executor delayed = CompletableFuture.delayedExecutor(delay, TimeUnit.MILLISECONDS, executor);
            delayed.execute(() -> attempt(call, n + 1, deadlineNanos, result));
        });
    }

    public static boolean isTimeout(Throwable t) {
        return t instanceof TimeoutException || (t instanceof CompletionException c && c.getCause() instanceof TimeoutException);
    }
}
