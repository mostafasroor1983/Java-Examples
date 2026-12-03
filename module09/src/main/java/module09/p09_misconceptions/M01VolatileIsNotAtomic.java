package module09.p09_misconceptions;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Misconception 1: "volatile makes count++ thread-safe (آمن عند الاستخدام من عدة خيوط معاً)."
 *
 * <p><b>Why it fails:</b> {@code volatile} guarantees VISIBILITY (every read sees the latest write) but not
 * ATOMICITY (الذرّية: تنفيذ العملية كوحدة لا تتجزأ). {@code count++} is three steps: read, add, write. Two threads can both read 5 and both write 6,
 * so one payment is not counted (a lost update (تحديث مفقود: كتابة خيطٍ تمحو كتابة خيطٍ آخر)).
 *
 * <p><b>Fix:</b> {@code AtomicLong.incrementAndGet()} (a single atomic read-modify-write), or {@code synchronized}.
 *
 * <p><b>Takeaway:</b> volatile is for flags and published references, not for counters.
 *
 * <p>The {@code betweenReadAndWrite} hook lets the test force the bad interleaving every time.
 */
public final class M01VolatileIsNotAtomic {
    private M01VolatileIsNotAtomic() {
    }

    /** BAD. */
    public static final class BadCounter {
        private volatile long count;

        public void increment(Runnable betweenReadAndWrite) {
            long read = count;              // 1. read
            betweenReadAndWrite.run();      //    the other thread reads the same value here
            count = read + 1;               // 2+3. add and write: overwrites the other increment
        }

        public long get() {
            return count;
        }
    }

    /** GOOD. */
    public static final class GoodCounter {
        private final AtomicLong count = new AtomicLong();

        public void increment(Runnable before) {
            before.run();
            count.incrementAndGet();        // read-add-write as one indivisible step
        }

        public long get() {
            return count.get();
        }
    }
}
