package module09.p09_misconceptions;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Misconception 5: "shutdown() waits for running tasks to finish."
 *
 * <p><b>Why it fails:</b> {@code shutdown()} only stops accepting new tasks and returns immediately. Code that
 * reads results (or exits the JVM, or closes the DB pool) right after it races with tasks still running.
 *
 * <p><b>Fix:</b> {@code shutdown()} then {@code awaitTermination(timeout)}; if it times out,
 * {@code shutdownNow()} (interrupts workers) and log what was dropped. On Java 19+ {@code close()} does the wait.
 *
 * <p><b>Takeaway:</b> graceful shutdown (إيقاف منظم بعد إنهاء العمل الجاري) = stop intake, wait with a deadline (موعد نهائي مطلق لإنهاء العملية), then force.
 */
public final class M05ShutdownDoesNotWait {
    private M05ShutdownDoesNotWait() {
    }

    /** BAD: returns as soon as intake is closed. */
    public static void badStop(ExecutorService pool) {
        pool.shutdown();
    }

    /** GOOD: returns true if everything finished in time. */
    public static boolean goodStop(ExecutorService pool, long timeoutMillis) throws InterruptedException {
        pool.shutdown();
        if (pool.awaitTermination(timeoutMillis, TimeUnit.MILLISECONDS)) {
            return true;
        }
        pool.shutdownNow();
        return false;
    }
}
