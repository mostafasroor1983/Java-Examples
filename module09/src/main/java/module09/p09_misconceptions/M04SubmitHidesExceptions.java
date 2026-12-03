package module09.p09_misconceptions;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;

/**
 * Misconception 4: "If a task submitted to an executor throws, I will see the exception."
 *
 * <p><b>Why it fails:</b> {@code submit()} catches the exception and stores it inside the returned
 * {@code Future}. If nobody calls {@code get()}, it is never logged and never rethrown: the failed payment just
 * disappears. (Only {@code execute()} lets it reach the thread's uncaught-exception handler.)
 *
 * <p><b>Fix:</b> keep the futures and call {@code get()} on each (or use {@code invokeAll},
 * {@code CompletableFuture} with {@code exceptionally}, or catch inside the task).
 *
 * <p><b>Takeaway:</b> a {@code Future} you never read is an exception you never see.
 */
public final class M04SubmitHidesExceptions {
    private M04SubmitHidesExceptions() {
    }

    /** BAD: fire and forget; returns how many failures it noticed (always 0). */
    public static int badRunBatch(ExecutorService pool, List<Runnable> tasks) {
        for (Runnable t : tasks) {
            pool.submit(t);
        }
        return 0;
    }

    /** GOOD: waits for every result and counts failures. */
    public static int goodRunBatch(ExecutorService pool, List<Runnable> tasks) throws InterruptedException {
        List<Future<?>> futures = new ArrayList<>();
        for (Runnable t : tasks) {
            futures.add(pool.submit(t));
        }
        int failures = 0;
        for (Future<?> f : futures) {
            try {
                f.get();
            } catch (ExecutionException e) {
                failures++;                 // e.getCause() is the task's exception
            }
        }
        return failures;
    }
}
