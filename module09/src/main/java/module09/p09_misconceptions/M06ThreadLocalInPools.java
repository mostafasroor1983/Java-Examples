package module09.p09_misconceptions;

/**
 * Misconception 6: "A ThreadLocal is cleaned up when my task ends."
 *
 * <p><b>Why it fails:</b> pool threads are reused. A value stored in a {@code ThreadLocal} lives as long as the
 * THREAD, not the task. The next request that runs on that thread sees the previous customer's id: wrong audit (التدقيق)
 * trail at best, a data leak at worst. (It also leaks memory if the value is large.)
 *
 * <p><b>Fix:</b> set and clear in {@code try/finally} around the task ({@code remove()} in {@code finally}).
 * On Java 21+ prefer {@code ScopedValue}, which is unbound automatically when the scope ends.
 *
 * <p><b>Takeaway:</b> anything you put in a ThreadLocal on a pool thread, you must remove.
 */
public final class M06ThreadLocalInPools {
    private M06ThreadLocalInPools() {
    }

    public static final ThreadLocal<String> CUSTOMER = new ThreadLocal<>();

    /** BAD: sets the context but never clears it. */
    public static Runnable badTask(String customerId, Runnable body) {
        return () -> {
            if (customerId != null) {
                CUSTOMER.set(customerId);
            }
            body.run();
        };
    }

    /** GOOD: the context exists exactly for the duration of the task. */
    public static Runnable goodTask(String customerId, Runnable body) {
        return () -> {
            if (customerId != null) {
                CUSTOMER.set(customerId);
            }
            try {
                body.run();
            } finally {
                CUSTOMER.remove();
            }
        };
    }
}
