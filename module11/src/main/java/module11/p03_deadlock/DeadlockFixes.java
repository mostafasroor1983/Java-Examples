package module11.p03_deadlock;

import java.math.BigDecimal;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Fix 1: global lock ordering (by account id).
 * Fix 2: tryLock with timeout (مهلة زمنية قصوى) + back-off (no ordering needed, but may livelock (انشغال بلا تقدّم: خيوط تتراجع لبعضها باستمرار) without jitter (عشوائية في التأخير لمنع تزامن المحاولات) - see module11.p04_livelock).
 * Fix 3: a single coarse lock (simplest, least concurrent).
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code BigDecimal.compareTo}: compares the value; {@code equals} also compares the scale ({@code 2.0} is not equal to {@code 2.00}).</li>
 *   <li>{@code ReentrantLock}: {@code lock()} then {@code try { } finally { unlock(); }}; adds {@code tryLock}, timeouts and Conditions.</li>
 *   <li>{@code tryLock(timeout)}: gives up instead of waiting forever, one way to avoid deadlocks (جمود متبادل: كل خيط ينتظر قفلاً يملكه الآخر).</li>
 *   <li>Interruption is a polite cancel request; after catching {@code InterruptedException}, restore it with {@code Thread.currentThread().interrupt()}.</li>
 * </ul>
 */
public final class DeadlockFixes {
    private DeadlockFixes() {
    }

    public static final class Account {
        final String id;
        final ReentrantLock lock = new ReentrantLock();
        BigDecimal balance;

        public Account(String id, BigDecimal balance) {
            this.id = id;
            this.balance = balance;
        }

        public BigDecimal balance() {
            lock.lock();
            try {
                return balance;
            } finally {
                lock.unlock();
            }
        }
    }

    /** Fix 1: always lock the lower id first. */
    public static void transferOrdered(Account from, Account to, BigDecimal amount) {
        Account first = from.id.compareTo(to.id) < 0 ? from : to;
        Account second = first == from ? to : from;
        first.lock.lock();
        try {
            second.lock.lock();
            try {
                move(from, to, amount);
            } finally {
                second.lock.unlock();
            }
        } finally {
            first.lock.unlock();
        }
    }

    /** Fix 2: tryLock both; on failure release everything and retry (إعادة المحاولة). Returns false after maxAttempts. */
    public static boolean transferTryLock(Account from, Account to, BigDecimal amount, int maxAttempts) throws InterruptedException {
        for (int attempt = 0; attempt < maxAttempts; attempt++) {
            if (from.lock.tryLock(5, TimeUnit.MILLISECONDS)) {
                try {
                    if (to.lock.tryLock(5, TimeUnit.MILLISECONDS)) {
                        try {
                            move(from, to, amount);
                            return true;
                        } finally {
                            to.lock.unlock();
                        }
                    }
                } finally {
                    from.lock.unlock();
                }
            }
            Thread.sleep(0, 1000 * (1 + (int) (Math.random() * 50))); // jittered back-off (<= 50 microseconds)
        }
        return false;
    }

    private static void move(Account from, Account to, BigDecimal amount) {
        if (from.balance.compareTo(amount) < 0) return; // insufficient: no-op for the demo
        from.balance = from.balance.subtract(amount);
        to.balance = to.balance.add(amount);
    }
}
