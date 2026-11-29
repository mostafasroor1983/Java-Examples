package module15.p03_transfer;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

/**
 * P03 - Transfer between accounts: atomic, no negative balances, no deadlock (جمود متبادل: كل خيط ينتظر قفلاً يملكه الآخر) (lock ordering by id), money conserved.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code BigDecimal.compareTo}: compares the value; {@code equals} also compares the scale ({@code 2.0} is not equal to {@code 2.00}).</li>
 *   <li>{@code signum()}: -1, 0 or 1; the clean test for negative / zero / positive amounts.</li>
 *   <li>{@code putIfAbsent(k, v)}: inserts only if absent; returns the existing value, or {@code null} if it inserted.</li>
 *   <li>{@code ConcurrentHashMap}: thread-safe (آمن عند الاستخدام من عدة خيوط معاً) map; use {@code compute}/{@code merge}/{@code putIfAbsent} for atomic updates, never get-then-put.</li>
 *   <li>{@code ReentrantLock}: {@code lock()} then {@code try { } finally { unlock(); }}; adds {@code tryLock}, timeouts (مهلة زمنية قصوى) and Conditions.</li>
 * </ul>
 */
public final class P03MoneyTransfer {
    public enum Result { OK, INSUFFICIENT_FUNDS, UNKNOWN_ACCOUNT, SAME_ACCOUNT, INVALID_AMOUNT }

    private static final class Account {
        final ReentrantLock lock = new ReentrantLock();
        BigDecimal balance;

        Account(BigDecimal balance) {
            this.balance = balance;
        }
    }

    private final Map<String, Account> accounts = new ConcurrentHashMap<>();

    public void open(String id, BigDecimal opening) {
        Objects.requireNonNull(id);
        if (opening.signum() < 0) throw new IllegalArgumentException("opening must be >= 0");
        if (accounts.putIfAbsent(id, new Account(opening)) != null) throw new IllegalStateException("exists: " + id);
    }

    public Result transfer(String fromId, String toId, BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) return Result.INVALID_AMOUNT;
        if (fromId.equals(toId)) return Result.SAME_ACCOUNT;
        Account from = accounts.get(fromId), to = accounts.get(toId);
        if (from == null || to == null) return Result.UNKNOWN_ACCOUNT;

        Account first = fromId.compareTo(toId) < 0 ? from : to;
        Account second = first == from ? to : from;
        first.lock.lock();
        try {
            second.lock.lock();
            try {
                if (from.balance.compareTo(amount) < 0) return Result.INSUFFICIENT_FUNDS;
                from.balance = from.balance.subtract(amount);
                to.balance = to.balance.add(amount);
                return Result.OK;
            } finally {
                second.lock.unlock();
            }
        } finally {
            first.lock.unlock();
        }
    }

    public BigDecimal balance(String id) {
        Account a = accounts.get(id);
        if (a == null) throw new IllegalArgumentException("unknown " + id);
        a.lock.lock();
        try {
            return a.balance;
        } finally {
            a.lock.unlock();
        }
    }

    public BigDecimal totalMoney() {
        BigDecimal t = BigDecimal.ZERO;
        for (String id : accounts.keySet()) t = t.add(balance(id));
        return t;
    }
}
