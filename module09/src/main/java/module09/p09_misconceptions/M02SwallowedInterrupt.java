package module09.p09_misconceptions;

/**
 * Misconception 2: "InterruptedException is noise; catching and ignoring it is fine."
 *
 * <p><b>Why it fails:</b> an interrupt is how Java asks a thread to stop (e.g. {@code shutdownNow()}, a
 * cancelled {@code Future}). Throwing {@code InterruptedException} CLEARS the thread's interrupt flag. If you
 * catch and ignore it, the request is lost: the worker keeps polling forever and the service cannot shut down.
 *
 * <p><b>Fix:</b> either rethrow, or restore the flag with {@code Thread.currentThread().interrupt()} and stop.
 *
 * <p><b>Takeaway:</b> never swallow an interrupt; pass it on or act on it.
 */
public final class M02SwallowedInterrupt {
    private M02SwallowedInterrupt() {
    }

    /** BAD: returns as if nothing happened; the flag is now false. */
    public static void badPause(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            // ignored
        }
    }

    /** GOOD: restores the flag so the caller's loop can see it and exit. */
    public static void goodPause(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
