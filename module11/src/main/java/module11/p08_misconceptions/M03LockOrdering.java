package module11.p08_misconceptions;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Misconception 3: "Locking the source account and then the target is safe."
 *
 * <p><b>Why it fails:</b> transfer(A→B) locks A then B; transfer(B→A) at the same moment locks B then A. Each
 * thread holds one lock and waits for the other: a deadlock (جمود متبادل: كل خيط ينتظر قفلاً يملكه الآخر) (all four Coffman conditions hold: mutual exclusion (استبعاد متبادل: خيط واحد فقط في كل مرة),
 * hold-and-wait, no preemption, circular wait). The BAD version uses {@code tryLock(timeout)} only so the test can
 * detect the deadlock instead of hanging.
 *
 * <p><b>Fix:</b> remove circular wait: always lock in a global order (here, by account id), whatever the
 * transfer direction.
 *
 * <p><b>Takeaway:</b> every thread must take locks in the same order.
 */
public final class M03LockOrdering {
    private M03LockOrdering() {
    }

    public static final class Account {
        final String id;
        final ReentrantLock lock = new ReentrantLock();
        long balance;

        public Account(String id, long balance) {
            this.id = id;
            this.balance = balance;
        }

        public long balance() {
            return balance;
        }
    }

    /** BAD: lock order depends on the direction. Returns false if it could not get the second lock (deadlock). */
    public static boolean badTransfer(Account from, Account to, long amount, Runnable afterFirstLock)
            throws InterruptedException {
        return badTransfer(from, to, amount, afterFirstLock, () -> { });
    }

    /**
     * Same as above; {@code beforeReleasingFirstLock} lets a test keep both threads holding their first lock until
     * both have given up on the second one (otherwise the first to time out would free the other).
     */
    public static boolean badTransfer(Account from, Account to, long amount, Runnable afterFirstLock,
                                      Runnable beforeReleasingFirstLock) throws InterruptedException {
        from.lock.lock();
        try {
            afterFirstLock.run();
            boolean gotSecond = to.lock.tryLock(300, TimeUnit.MILLISECONDS);  // with lock(): waits forever
            if (gotSecond) {
                try {
                    from.balance -= amount;
                    to.balance += amount;
                } finally {
                    to.lock.unlock();
                }
            }
            beforeReleasingFirstLock.run();
            return gotSecond;
        } finally {
            from.lock.unlock();
        }
    }

    /** GOOD: global order by id. */
    public static void goodTransfer(Account from, Account to, long amount) {
        Account first = from.id.compareTo(to.id) < 0 ? from : to;
        Account second = first == from ? to : from;
        first.lock.lock();
        try {
            second.lock.lock();
            try {
                from.balance -= amount;
                to.balance += amount;
            } finally {
                second.lock.unlock();
            }
        } finally {
            first.lock.unlock();
        }
    }
}
