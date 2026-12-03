package module11.p08_misconceptions;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.function.Function;

/**
 * Misconception 2: "With a read-write lock I can upgrade a read lock to a write lock."
 *
 * <p><b>Why it fails:</b> {@code ReentrantReadWriteLock} does not support upgrading. The write lock waits for
 * ALL read locks to be released, including the one the same thread holds, so {@code writeLock().lock()} while
 * holding the read lock blocks forever (a self-deadlock). Here we use {@code tryLock()} to show it would never
 * be granted.
 *
 * <p><b>Fix:</b> release the read lock, take the write lock, then CHECK AGAIN (another thread may have filled
 * the cache in the gap). Downgrading (write then read) is allowed.
 *
 * <p><b>Takeaway:</b> read → write needs release, re-acquire and re-check.
 */
public final class M02ReadWriteUpgrade {
    private M02ReadWriteUpgrade() {
    }

    public static final class RateCache {
        private final ReentrantReadWriteLock rw = new ReentrantReadWriteLock();
        private final Map<String, String> rates = new HashMap<>();

        /** BAD: tries to upgrade; returns null where a real lock() would hang forever. */
        public String badGet(String pair, Function<String, String> load) {
            rw.readLock().lock();
            try {
                String r = rates.get(pair);
                if (r != null) {
                    return r;
                }
                if (!rw.writeLock().tryLock()) {     // would block forever with lock()
                    return null;
                }
                try {
                    r = load.apply(pair);
                    rates.put(pair, r);
                    return r;
                } finally {
                    rw.writeLock().unlock();
                }
            } finally {
                rw.readLock().unlock();
            }
        }

        /** GOOD: release, re-acquire as writer, re-check. */
        public String goodGet(String pair, Function<String, String> load) {
            rw.readLock().lock();
            try {
                String r = rates.get(pair);
                if (r != null) {
                    return r;
                }
            } finally {
                rw.readLock().unlock();
            }
            rw.writeLock().lock();
            try {
                return rates.computeIfAbsent(pair, load);   // re-check under the write lock
            } finally {
                rw.writeLock().unlock();
            }
        }
    }
}
