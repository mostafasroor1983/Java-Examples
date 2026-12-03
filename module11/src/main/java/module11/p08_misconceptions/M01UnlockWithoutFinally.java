package module11.p08_misconceptions;

import java.util.concurrent.locks.ReentrantLock;

/**
 * Misconception 1: "lock(); work(); unlock(); is enough."
 *
 * <p><b>Why it fails:</b> if {@code work()} throws, {@code unlock()} never runs. Unlike {@code synchronized},
 * an explicit {@code Lock} is not released automatically: every later caller for that account blocks forever.
 *
 * <p><b>Fix:</b> {@code lock()} immediately before {@code try}, {@code unlock()} in {@code finally}.
 *
 * <p><b>Takeaway:</b> explicit locks need explicit, exception-safe release.
 */
public final class M01UnlockWithoutFinally {
    private M01UnlockWithoutFinally() {
    }

    /** BAD. */
    public static void badDebit(ReentrantLock lock, Runnable work) {
        lock.lock();
        work.run();                         // throws -> unlock is skipped
        lock.unlock();
    }

    /** GOOD. */
    public static void goodDebit(ReentrantLock lock, Runnable work) {
        lock.lock();
        try {
            work.run();
        } finally {
            lock.unlock();
        }
    }
}
