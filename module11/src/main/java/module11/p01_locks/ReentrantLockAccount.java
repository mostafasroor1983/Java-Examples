package module11.p01_locks;

import java.math.BigDecimal;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

/**
 * ReentrantLock over synchronized when you need: tryLock with timeout (مهلة زمنية قصوى), interruptible lock, fairness,
 * multiple Conditions, or lock/unlock across method boundaries. Always unlock in finally.
 *
 * <p><b>Thread safety:</b> YES. {@code balance} is only used while holding {@code lock}, and the lock is always
 * released in {@code finally}, even on errors. {@code awaitWithdraw} can wait for money to arrive: {@code deposit}
 * wakes it up. {@code tryWithdraw} gives up after a timeout instead of waiting forever. The same thread may take
 * the lock twice, so {@code audit()} can call {@code balance()}.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code BigDecimal.compareTo}: compares the value; {@code equals} also compares the scale ({@code 2.0} is not equal to {@code 2.00}).</li>
 *   <li>{@code ReentrantLock}: {@code lock()} then {@code try { } finally { unlock(); }}; adds {@code tryLock}, timeouts and Conditions.</li>
 *   <li>{@code tryLock(timeout)}: gives up instead of waiting forever, one way to avoid deadlocks (جمود متبادل: كل خيط ينتظر قفلاً يملكه الآخر).</li>
 *   <li>{@code lockInterruptibly()}: waits for the lock but can be cancelled with {@code interrupt()}.</li>
 *   <li>{@code Condition}: {@code await()} releases the lock while waiting; always wait in a {@code while} loop.</li>
 *   <li>{@code awaitNanos(t)}: waits up to a timeout and returns the time left ({@code <= 0} means timed out).</li>
 *   <li>Interruption is a polite cancel request; after catching {@code InterruptedException}, restore it with {@code Thread.currentThread().interrupt()}.</li>
 * </ul>
 */
public final class ReentrantLockAccount {
    private final ReentrantLock lock;
    private final Condition fundsAvailable;
    private BigDecimal balance;

    public ReentrantLockAccount(BigDecimal opening, boolean fair) {
        this.lock = new ReentrantLock(fair);
        this.fundsAvailable = lock.newCondition();
        this.balance = opening;
    }

    public void deposit(BigDecimal amount) {
        lock.lock();
        try {
            balance = balance.add(amount);
            fundsAvailable.signalAll(); // wake waiters blocked in awaitWithdraw
        } finally {
            lock.unlock();
        }
    }

    /** Non-blocking attempt: returns false instead of waiting if the lock is busy or funds are short. */
    public boolean tryWithdraw(BigDecimal amount, long timeout, TimeUnit unit) throws InterruptedException {
        if (!lock.tryLock(timeout, unit)) return false;
        try {
            if (balance.compareTo(amount) < 0) return false;
            balance = balance.subtract(amount);
            return true;
        } finally {
            lock.unlock();
        }
    }

    /** Condition: wait until funds are available or timeout. The classic use case a monitor cannot express cleanly with multiple conditions. */
    public boolean awaitWithdraw(BigDecimal amount, long timeout, TimeUnit unit) throws InterruptedException {
        long nanos = unit.toNanos(timeout);
        lock.lockInterruptibly();
        try {
            while (balance.compareTo(amount) < 0) {
                if (nanos <= 0) return false;
                nanos = fundsAvailable.awaitNanos(nanos);
            }
            balance = balance.subtract(amount);
            return true;
        } finally {
            lock.unlock();
        }
    }

    /** Reentrancy (قابل لإعادة الدخول: يمكن للخيط نفسه أخذ القفل مرة أخرى): the same thread can take the lock again (audit (التدقيق) calls balance while holding it). */
    public String audit() {
        lock.lock();
        try {
            return "balance=" + balance() + " holds=" + lock.getHoldCount();
        } finally {
            lock.unlock();
        }
    }

    public BigDecimal balance() {
        lock.lock();
        try {
            return balance;
        } finally {
            lock.unlock();
        }
    }

    public boolean isFair() {
        return lock.isFair();
    }
}
