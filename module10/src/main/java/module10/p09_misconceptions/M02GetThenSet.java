package module10.p09_misconceptions;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Misconception 2: "Using an Atomic class makes my update atomic."
 *
 * <p><b>Why it fails:</b> each method of {@code AtomicLong} is atomic, but {@code a.set(a.get() + x)} is two
 * calls. Another thread can update in between and its change is overwritten: the same lost update (تحديث مفقود: كتابة خيطٍ تمحو كتابة خيطٍ آخر) as with a
 * plain {@code long}.
 *
 * <p><b>Fix:</b> one call that does read-modify-write: {@code addAndGet}, {@code updateAndGet},
 * {@code accumulateAndGet}, or an explicit CAS loop.
 *
 * <p><b>Takeaway:</b> the unit of atomicity (الذرّية: تنفيذ العملية كوحدة لا تتجزأ) is ONE method call.
 */
public final class M02GetThenSet {
    private M02GetThenSet() {
    }

    /** BAD. */
    public static void badDeposit(AtomicLong balance, long amount, Runnable betweenGetAndSet) {
        long current = balance.get();
        betweenGetAndSet.run();
        balance.set(current + amount);
    }

    /** GOOD. */
    public static void goodDeposit(AtomicLong balance, long amount, Runnable before) {
        before.run();
        balance.addAndGet(amount);
    }
}
