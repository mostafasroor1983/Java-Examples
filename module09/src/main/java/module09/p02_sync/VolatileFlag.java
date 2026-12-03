package module09.p02_sync;

/**
 * The correct use of volatile: a flag written by one thread and read by others.
 * Without volatile the JIT (المترجم الفوري أثناء التشغيل) may hoist the read out of the loop and the worker never stops.
 *
 * <p><b>Thread safety:</b> YES, when one thread runs the loop and another thread calls {@code stop()}. {@code
 * running} is volatile, so the running thread is guaranteed to see the change and stop. Without volatile, it might
 * never see it and loop forever. Watch out: {@code iterations} has no protection; it is safe only because one
 * thread uses it.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code volatile}: writes become visible to other threads; it does not make {@code x++} atomic.</li>
 * </ul>
 */
public final class VolatileFlag {
    private volatile boolean running = true;
    private long iterations;

    public void stop() {
        running = false;
    }

    /** Spins until stop(); returns iterations. The volatile read happens every iteration. */
    public long runUntilStopped() {
        while (running) {
            iterations++;
        }
        return iterations;
    }
}
