package com.revolut.buildit.p10_misconceptions;

/**
 * Misconception 6: "Refill = elapsed / period tokens, then set lastRefill = now."
 *
 * <p><b>Why it fails:</b> integer division drops the fractional progress. With 1 token per 1000 ms and a client
 * calling every 600 ms: at 600 ms, 600/1000 = 0 tokens are added but {@code lastRefill} moves to 600, so the
 * 600 ms of progress is thrown away. It happens again at every call: the bucket (خانة في جدول التجزئة) NEVER refills for a steady
 * client, which gets rejected forever.
 *
 * <p><b>Fix:</b> advance {@code lastRefill} only by the time actually converted into tokens
 * ({@code lastRefill += tokens * period}), keeping the remainder for next time.
 *
 * <p><b>Takeaway:</b> when converting time to units, carry the remainder.
 */
public final class M06TokenBucketRefill {
    private M06TokenBucketRefill() {
    }

    /** BAD. */
    public static final class BadBucket {
        private final long periodMillis;
        private final long capacity;
        private long tokens;
        private long lastRefill;

        public BadBucket(long capacity, long periodMillis, long now) {
            this.capacity = capacity;
            this.periodMillis = periodMillis;
            this.tokens = capacity;
            this.lastRefill = now;
        }

        public synchronized boolean tryAcquire(long now) {
            long add = (now - lastRefill) / periodMillis;
            tokens = Math.min(capacity, tokens + add);
            lastRefill = now;               // throws away the remainder
            if (tokens > 0) {
                tokens--;
                return true;
            }
            return false;
        }
    }

    /** GOOD. */
    public static final class GoodBucket {
        private final long periodMillis;
        private final long capacity;
        private long tokens;
        private long lastRefill;

        public GoodBucket(long capacity, long periodMillis, long now) {
            this.capacity = capacity;
            this.periodMillis = periodMillis;
            this.tokens = capacity;
            this.lastRefill = now;
        }

        public synchronized boolean tryAcquire(long now) {
            long add = (now - lastRefill) / periodMillis;
            if (add > 0) {
                tokens = Math.min(capacity, tokens + add);
                lastRefill += add * periodMillis;   // keep the remainder
            }
            if (tokens > 0) {
                tokens--;
                return true;
            }
            return false;
        }
    }
}
