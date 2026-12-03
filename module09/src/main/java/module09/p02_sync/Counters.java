package module09.p02_sync;

import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.LongAdder;

/**
 * Four counters: one broken, three correct in different ways. Tests hammer them with N threads.
 *
 * <p><b>Thread safety:</b> Two NO, three YES. {@code UnsafeCounter}: NO, {@code count++} is three steps (read,
 * add, write), and threads overwrite each other. {@code VolatileCounter}: NO, volatile only makes the value
 * visible to other threads; {@code ++} is still three steps. {@code SynchronizedCounter} (a lock), {@code
 * AtomicCounter} (an atomic instruction) and {@code AdderCounter}: YES.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code volatile}: writes become visible to other threads; it does not make {@code x++} atomic.</li>
 *   <li>{@code incrementAndGet()} etc.: atomic {@code ++}/{@code --}/{@code +=} on Atomic* types.</li>
 *   <li>{@code LongAdder}: striped counter (تقسيم القفل/العداد إلى شرائح لتقليل التنافس), faster than AtomicLong under contention (تنافس الخيوط على المورد نفسه); {@code sum()} is not a snapshot (لقطة متسقة للحالة في لحظة واحدة).</li>
 * </ul>
 */
public final class Counters {
    private Counters() {
    }

    public interface Counter {
        void increment();

        long value();
    }

    /** BAD: ++ is read-modify-write; lost updates (تحديث مفقود: كتابة خيطٍ تمحو كتابة خيطٍ آخر) under contention. */
    public static final class UnsafeCounter implements Counter {
        private long count;

        @Override
        public void increment() {
            count++;
        }

        @Override
        public long value() {
            return count;
        }
    }

    /** BAD: volatile gives visibility, not atomicity (الذرّية: تنفيذ العملية كوحدة لا تتجزأ). ++ is still three operations. */
    public static final class VolatileCounter implements Counter {
        private volatile long count;

        @Override
        public void increment() {
            count++;
        }

        @Override
        public long value() {
            return count;
        }
    }

    /** GOOD: intrinsic lock (القفل الضمني لكل كائن المستخدم مع synchronized) makes increment atomic and publishes the value. */
    public static final class SynchronizedCounter implements Counter {
        private long count;

        @Override
        public synchronized void increment() {
            count++;
        }

        @Override
        public synchronized long value() {
            return count;
        }
    }

    /** GOOD: CAS loop inside AtomicLong. */
    public static final class AtomicCounter implements Counter {
        private final AtomicLong count = new AtomicLong();

        @Override
        public void increment() {
            count.incrementAndGet();
        }

        @Override
        public long value() {
            return count.get();
        }
    }

    /** GOOD: striped cells; best for write-heavy counters read rarely. */
    public static final class AdderCounter implements Counter {
        private final LongAdder adder = new LongAdder();

        @Override
        public void increment() {
            adder.increment();
        }

        @Override
        public long value() {
            return adder.sum();
        }
    }
}
