package module14.p09_contention;

import java.math.BigDecimal;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Lock contention (تنافس الخيوط على المورد نفسه): one coarse lock serialises everything; striping by key (or using CHM's per-bin locking)
 * lets independent accounts proceed in parallel. Also: shrink the critical section (المقطع الحرج الذي يحميه القفل) (compute outside, publish inside).
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code Math.floorDiv}/{@code floorMod}: round towards negative infinity; {@code floorMod} is never negative for a positive divisor.</li>
 *   <li>{@code merge(k, v, fn)}: insert if absent, otherwise combine with the old value; ideal for counting and summing.</li>
 *   <li>{@code getOrDefault(k, d)}: the value, or {@code d} for a missing key (does not store {@code d}).</li>
 *   <li>{@code ConcurrentHashMap}: thread-safe (آمن عند الاستخدام من عدة خيوط معاً) map; use {@code compute}/{@code merge}/{@code putIfAbsent} for atomic updates, never get-then-put.</li>
 *   <li>{@code ReentrantLock}: {@code lock()} then {@code try { } finally { unlock(); }}; adds {@code tryLock}, timeouts (مهلة زمنية قصوى) and Conditions.</li>
 *   <li>{@code CountDownLatch}: one-shot gate; {@code await()} blocks until {@code countDown()} was called N times.</li>
 *   <li>Interruption is a polite cancel request; after catching {@code InterruptedException}, restore it with {@code Thread.currentThread().interrupt()}.</li>
 *   <li>{@code System.nanoTime()}: a monotonic clock (رتيب: لا يرجع للخلف) for measuring durations, not the time of day.</li>
 * </ul>
 */
public final class LockContentionDemo {
    private LockContentionDemo() {
    }

    public interface BalanceStore {
        void credit(String account, BigDecimal amount);

        BigDecimal balance(String account);
    }

    /** BAD: one global lock for all accounts. */
    public static final class CoarseLocked implements BalanceStore {
        private final java.util.Map<String, BigDecimal> balances = new java.util.HashMap<>();

        public synchronized void credit(String account, BigDecimal amount) {
            balances.merge(account, amount, BigDecimal::add);
        }

        public synchronized BigDecimal balance(String account) {
            return balances.getOrDefault(account, BigDecimal.ZERO);
        }
    }

    /** GOOD: lock striping (تقسيم القفل/العداد إلى شرائح لتقليل التنافس) - accounts hash to one of N locks. */
    public static final class Striped implements BalanceStore {
        private final ReentrantLock[] locks;
        private final java.util.List<java.util.Map<String, BigDecimal>> shards; // List avoids a raw generic array

        public Striped(int stripes) {
            locks = new ReentrantLock[stripes];
            shards = new java.util.ArrayList<>(stripes);
            for (int i = 0; i < stripes; i++) {
                locks[i] = new ReentrantLock();
                shards.add(new java.util.HashMap<>());
            }
        }

        private int stripe(String account) {
            return Math.floorMod(account.hashCode(), locks.length);
        }

        public void credit(String account, BigDecimal amount) {
            int s = stripe(account);
            locks[s].lock();
            try {
                shards.get(s).merge(account, amount, BigDecimal::add);
            } finally {
                locks[s].unlock();
            }
        }

        public BigDecimal balance(String account) {
            int s = stripe(account);
            locks[s].lock();
            try {
                return shards.get(s).getOrDefault(account, BigDecimal.ZERO);
            } finally {
                locks[s].unlock();
            }
        }
    }

    /** BEST for this shape: CHM does the striping for you with per-bin locking. */
    public static final class Chm implements BalanceStore {
        private final ConcurrentHashMap<String, BigDecimal> balances = new ConcurrentHashMap<>();

        public void credit(String account, BigDecimal amount) {
            balances.merge(account, amount, BigDecimal::add);
        }

        public BigDecimal balance(String account) {
            return balances.getOrDefault(account, BigDecimal.ZERO);
        }
    }

    /** Hammer: `threads` threads each credit `perThread` times, each thread to its own account. Returns nanos. */
    public static long hammer(BalanceStore store, int threads, int perThread) throws InterruptedException {
        CountDownLatch start = new CountDownLatch(1), done = new CountDownLatch(threads);
        for (int t = 0; t < threads; t++) {
            String account = "acc-" + t;
            new Thread(() -> {
                try {
                    start.await();
                    for (int i = 0; i < perThread; i++) store.credit(account, BigDecimal.ONE);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    done.countDown();
                }
            }).start();
        }
        long t0 = System.nanoTime();
        start.countDown();
        done.await();
        return System.nanoTime() - t0;
    }
}
