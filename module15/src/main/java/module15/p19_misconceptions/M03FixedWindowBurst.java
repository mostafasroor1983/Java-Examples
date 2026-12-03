package module15.p19_misconceptions;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Misconception 3: "A fixed-window (نافذة زمنية ثابتة تبدأ من جديد كل فترة) counter enforces N requests per second."
 *
 * <p><b>Why it fails:</b> the counter resets at each window boundary. A client sends N requests at 0.999 s and N
 * more at 1.000 s: 2N requests within 2 ms, all accepted. A partner limit of "10/s" is broken by a factor of 2.
 *
 * <p><b>Fix:</b> a sliding window (نافذة منزلقة تتحرك مع الزمن) (log of timestamps, or a weighted pair of windows) or a token bucket (دلو الرموز: رصيد يُعاد ملؤه بمعدل ثابت): the limit
 * holds over ANY 1-second interval.
 *
 * <p><b>Takeaway:</b> fixed windows allow up to 2× the limit at the edges.
 */
public final class M03FixedWindowBurst {
    private M03FixedWindowBurst() {
    }

    /** BAD. */
    public static final class FixedWindow {
        private final int limit;
        private long window = -1;
        private int count;

        public FixedWindow(int limit) {
            this.limit = limit;
        }

        public synchronized boolean allow(long nowMillis) {
            long w = nowMillis / 1000;
            if (w != window) {
                window = w;
                count = 0;
            }
            return ++count <= limit;
        }
    }

    /** GOOD: sliding log. */
    public static final class SlidingLog {
        private final int limit;
        private final Deque<Long> times = new ArrayDeque<>();

        public SlidingLog(int limit) {
            this.limit = limit;
        }

        public synchronized boolean allow(long nowMillis) {
            while (!times.isEmpty() && times.peekFirst() <= nowMillis - 1000) {
                times.pollFirst();
            }
            if (times.size() >= limit) {
                return false;
            }
            times.addLast(nowMillis);
            return true;
        }
    }
}
