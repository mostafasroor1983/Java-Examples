package module11.p08_misconceptions;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Misconception 4: "A task can submit a sub-task to its own pool and wait for it."
 *
 * <p><b>Why it fails:</b> if every pool thread is busy waiting for a sub-task, the sub-tasks sit in the queue
 * with no thread to run them: thread-starvation deadlock (جمود متبادل: كل خيط ينتظر قفلاً يملكه الآخر). It appears only under load (when all threads are
 * busy), so it passes every unit test with a big pool. A 1-thread pool shows it immediately.
 *
 * <p><b>Fix:</b> do not block a pool thread on work queued to the same pool. Use a separate pool for
 * dependent work, or compose asynchronously ({@code thenCompose}) instead of {@code get()}.
 *
 * <p><b>Takeaway:</b> blocking on your own pool turns load into deadlock.
 */
public final class M04NestedSubmitStarvation {
    private M04NestedSubmitStarvation() {
    }

    /** BAD: the outer task waits for an inner task queued behind it. */
    public static String badSettle(ExecutorService pool) throws Exception {
        return pool.submit(() -> {
            var fx = pool.submit(() -> "1.0850");
            return "settled at " + fx.get(300, TimeUnit.MILLISECONDS);  // no free thread -> times out
        }).get(2, TimeUnit.SECONDS);
    }

    /** GOOD: the inner call runs on a different pool. */
    public static String goodSettle(ExecutorService pool, ExecutorService fxPool)
            throws InterruptedException, ExecutionException, TimeoutException {
        return pool.submit(() -> {
            var fx = fxPool.submit(() -> "1.0850");
            return "settled at " + fx.get(300, TimeUnit.MILLISECONDS);
        }).get(2, TimeUnit.SECONDS);
    }
}
