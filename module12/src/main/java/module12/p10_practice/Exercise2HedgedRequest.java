package module12.p10_practice;

import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * Exercise 2 (hedged requests (طلب احتياطي موازٍ لتقليل زمن الاستجابة البطيء): delayedExecutor + first-wins) - cut tail latency (زمن استجابة الشريحة الأبطأ مثل p99) for READ-ONLY calls. Reference solution.
 *
 * <p>Send the request to the primary. If it has not answered after {@code hedgeDelay} (about its p95 latency), also
 * send it to the secondary; return whichever answers first and cancel the other future. If the primary fails fast,
 * hedge immediately. The result fails only if BOTH fail.
 *
 * <p>Safety: hedge only IDEMPOTENT (عدم التكرار: إعادة التنفيذ لا تغيّر النتيجة) reads (balance lookup, FX quote (عرض سعر صالح لفترة محددة), KYC (اعرف عميلك: التحقق من هوية العميل) status). Hedging a payment submission without an
 * idempotency key (مفتاح عدم التكرار: يضمن تنفيذ الطلب مرة واحدة) is how you pay twice.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code whenComplete}: side effect (أثر جانبي: تغيير حالة خارج الدالة) on completion; does not change the result.</li>
 *   <li>{@code completedFuture}/{@code failedFuture}: futures that are already done, handy for fallbacks (بديل احتياطي عند الفشل) and tests.</li>
 * </ul>
 */
public final class Exercise2HedgedRequest {
    private Exercise2HedgedRequest() {
    }

    public record Answer<T>(T value, String source) { }

    public static <T> CompletableFuture<Answer<T>> hedged(Supplier<CompletableFuture<T>> primary,
                                                           Supplier<CompletableFuture<T>> secondary,
                                                           Duration hedgeDelay, Executor executor) {
        Objects.requireNonNull(executor);
        CompletableFuture<Answer<T>> result = new CompletableFuture<>();
        CompletableFuture<T> p = primary.get();
        CompletableFuture<T>[] s = newArray();

        Runnable startSecondary = () -> {
            synchronized (s) {
                if (s[0] != null || result.isDone()) return; // start at most once, never after a winner
                s[0] = secondary.get();
            }
            s[0].whenComplete((v, e) -> {
                if (e == null) {
                    if (result.complete(new Answer<>(v, "secondary"))) p.cancel(true);
                } else if (p.isCompletedExceptionally()) {
                    result.completeExceptionally(e); // both failed
                }
            });
        };

        p.whenComplete((v, e) -> {
            if (e == null) {
                if (result.complete(new Answer<>(v, "primary"))) {
                    synchronized (s) {
                        if (s[0] != null) s[0].cancel(true);
                    }
                }
            } else {
                boolean secondaryFailedAlready;
                synchronized (s) {
                    secondaryFailedAlready = s[0] != null && s[0].isCompletedExceptionally();
                }
                if (secondaryFailedAlready) result.completeExceptionally(e);
                else startSecondary.run(); // primary failed fast: hedge now
            }
        });
        CompletableFuture.delayedExecutor(hedgeDelay.toMillis(), TimeUnit.MILLISECONDS, executor).execute(startSecondary);
        return result;
    }

    @SuppressWarnings("unchecked") // single-element holder array; only CompletableFuture<T> is ever stored
    private static <T> CompletableFuture<T>[] newArray() {
        return (CompletableFuture<T>[]) new CompletableFuture<?>[1];
    }
}
