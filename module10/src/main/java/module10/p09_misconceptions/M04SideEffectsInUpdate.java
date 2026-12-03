package module10.p09_misconceptions;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Misconception 4: "The function I pass to updateAndGet runs once."
 *
 * <p><b>Why it fails:</b> {@code updateAndGet} is a CAS loop: read, apply the function, try to CAS; if another
 * thread changed the value meanwhile, it applies the function AGAIN to the new value. A side effect (أثر جانبي: تغيير حالة خارج الدالة) inside the
 * function (send an SMS, write an audit (التدقيق) row, increment a metric) happens once per attempt.
 *
 * <p><b>Fix:</b> the function must be pure (no side effects, result depends only on the input). Do side effects
 * once, after the update, using the returned value.
 *
 * <p><b>Takeaway:</b> lock-free (خالٍ من الأقفال: يتقدم خيط واحد على الأقل دائماً) code may run your function any number of times; only the last result counts.
 *
 * <p>The test simulates "another thread wins the race" by changing the value from inside the first attempt.
 */
public final class M04SideEffectsInUpdate {
    private M04SideEffectsInUpdate() {
    }

    /** BAD: the notification is inside the retried (إعادة المحاولة) function. */
    public static long badWithdraw(AtomicLong balance, long amount, AtomicInteger smsSent, Runnable duringFirstAttempt) {
        boolean[] first = {true};
        return balance.updateAndGet(b -> {
            smsSent.incrementAndGet();      // side effect: repeated on every retry
            if (first[0]) {
                first[0] = false;
                duringFirstAttempt.run();   // another update lands here, so this CAS will fail
            }
            return b - amount;
        });
    }

    /** GOOD: pure function, side effect after success. */
    public static long goodWithdraw(AtomicLong balance, long amount, AtomicInteger smsSent, Runnable duringFirstAttempt) {
        boolean[] first = {true};
        long result = balance.updateAndGet(b -> {
            if (first[0]) {
                first[0] = false;
                duringFirstAttempt.run();
            }
            return b - amount;
        });
        smsSent.incrementAndGet();          // exactly once
        return result;
    }
}
