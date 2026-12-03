package module15.p19_misconceptions;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Misconception 5: "Retry (إعادة المحاولة) after a fixed delay is a good retry policy."
 *
 * <p><b>Why it fails:</b> when a dependency fails, ALL clients fail at the same moment and, with a fixed delay,
 * retry at the same moment too: synchronized waves (a "thundering herd (اندفاع جماعي: طلبات كثيرة في اللحظة نفسها)") that hit the recovering service at full
 * load again and again.
 *
 * <p><b>Fix:</b> exponential backoff (تأخير أُسّي متزايد بين المحاولات) (base × 2^attempt) with a cap, and FULL JITTER (عشوائية في التأخير لمنع تزامن المحاولات): a random delay between 0 and
 * that value, so clients spread out.
 *
 * <p><b>Takeaway:</b> retries need backoff, a cap, jitter and a limit.
 */
public final class M05RetryWithoutJitter {
    private M05RetryWithoutJitter() {
    }

    /** BAD: same delay for every client and attempt. */
    public static List<Long> badDelays(int attempts) {
        List<Long> out = new ArrayList<>();
        for (int i = 0; i < attempts; i++) {
            out.add(1_000L);
        }
        return out;
    }

    /** GOOD: exponential, capped, full jitter. */
    public static List<Long> goodDelays(int attempts, long baseMillis, long capMillis, Random random) {
        List<Long> out = new ArrayList<>();
        for (int i = 0; i < attempts; i++) {
            long ceiling = Math.min(capMillis, baseMillis << Math.min(i, 30));
            out.add((long) (random.nextDouble() * ceiling));
        }
        return out;
    }
}
