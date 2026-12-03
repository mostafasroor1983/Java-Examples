package module12.p11_misconceptions;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;

/**
 * Misconception 3: "cancel(true) / orTimeout stops the running work."
 *
 * <p><b>Why it fails:</b> a {@code CompletableFuture} is just a result holder. {@code cancel(true)} completes it
 * with {@code CancellationException}, but the {@code mayInterruptIfRunning} flag is IGNORED: the thread running
 * the task is not interrupted and the task runs to the end (the payment may still be sent). {@code orTimeout} works
 * the same way.
 *
 * <p><b>Fix:</b> if the work must really stop, submit it to an {@code ExecutorService} and cancel the
 * {@code Future} it returns ({@code FutureTask} does interrupt), and make the task respond to interrupts.
 * Even then, design remote calls to be idempotent (عدم التكرار: إعادة التنفيذ لا تغيّر النتيجة): cancelling locally does not undo a request already sent.
 *
 * <p><b>Takeaway:</b> cancelling a CompletableFuture cancels the waiting, not the work.
 */
public final class M03CancelDoesNotInterrupt {
    private M03CancelDoesNotInterrupt() {
    }

    /** BAD: the cancel only affects the future. */
    public static CompletableFuture<Void> badStart(Runnable interruptibleWork, ExecutorService pool) {
        return CompletableFuture.runAsync(interruptibleWork, pool);
    }

    /** GOOD: a FutureTask from the executor interrupts the worker on cancel(true). */
    public static Future<?> goodStart(Runnable interruptibleWork, ExecutorService pool) {
        return pool.submit(interruptibleWork);
    }
}
