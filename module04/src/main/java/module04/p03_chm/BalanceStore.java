package module04.p03_chm;

import javax.crypto.spec.PSource;
import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * ConcurrentHashMap atomic operations: compute, merge, putIfAbsent, replace(k, old, new).
 * The rule: one CHM call = one atomic step. get-then-put is NOT atomic.
 *
 * <p><b>Thread safety:</b> YES. Each change to a balance is a single map call ({@code merge}, {@code
 * computeIfPresent}, {@code putIfAbsent}), and the map makes each call happen all at once, with no gap for another
 * thread. For example, a debit checks the funds and subtracts in the same step, so two debits can't both spend the
 * same money. Watch out: {@code totalApprox()} may be slightly out of date.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code BigDecimal.compareTo}: compares the value; {@code equals} also compares the scale ({@code 2.0} is not equal to {@code 2.00}).</li>
 *   <li>{@code signum()}: -1, 0 or 1; the clean test for negative / zero / positive amounts.</li>
 *   <li>{@code computeIfPresent(k, f)}: updates only an existing key; returning {@code null} removes it.</li>
 *   <li>{@code merge(k, v, fn)}: insert if absent, otherwise combine with the old value; ideal for counting and summing.</li>
 *   <li>{@code putIfAbsent(k, v)}: inserts only if absent; returns the existing value, or {@code null} if it inserted.</li>
 *   <li>{@code List.copyOf}/{@code Set.copyOf}/{@code Map.copyOf}: immutable (غير قابل للتغيير بعد الإنشاء) copies; reject {@code null}s.</li>
 *   <li>{@code ConcurrentHashMap}: thread-safe (آمن عند الاستخدام من عدة خيوط معاً) map; use {@code compute}/{@code merge}/{@code putIfAbsent} for atomic updates, never get-then-put.</li>
 *   <li>{@code reduce(identity, op)}: the identity must be neutral and {@code op} associative (تجميعي: طريقة تجميع العمليات لا تغيّر النتيجة) (required for parallel).</li>
 *   <li>{@code Optional.ofNullable(x)}: empty if {@code x} is {@code null}.</li>
 * </ul>
 */
public final class BalanceStore {
    private final ConcurrentHashMap<String, BigDecimal> balances = new ConcurrentHashMap<>();

    public void open(String accountId, BigDecimal opening) {
        if (balances.putIfAbsent(accountId, opening) != null) {
            throw new IllegalStateException("account exists: " + accountId);
        }
    }

    /** Atomic credit via merge. */
    public BigDecimal credit(String accountId, BigDecimal amount) {
        requirePositive(amount);
        return balances.merge(accountId, amount, BigDecimal::add);
    }

    /** Atomic debit (قيد خصم من الحساب) with invariant (ثابت يجب أن يبقى صحيحاً دائماً) check via computeIfPresent: throwing aborts the update. */
    public BigDecimal debit(String accountId, BigDecimal amount) {
        requirePositive(amount);

        // computeIfPresent: if the key is absent => return null
        BigDecimal result = balances.computeIfPresent(accountId, (id, bal) -> {
            if (bal.compareTo(amount) < 0) {
                throw new InsufficientFundsException(id, bal, amount);
            }
            return bal.subtract(amount);
        });
        if (result == null) {
            throw new IllegalArgumentException("unknown account " + accountId);
        }
        return result;
    }

    /** Optimistic update using replace(key, expected, new) - a CAS on the value. */
    public boolean debitOptimistic(String accountId, BigDecimal amount) {
        requirePositive(amount);
        while (true) {
            BigDecimal current = balances.get(accountId);
            if (current == null) throw new IllegalArgumentException("unknown account " + accountId);
            if (current.compareTo(amount) < 0) return false;
            if (balances.replace(accountId, current, current.subtract(amount))) {
                return true;
            }
            // lost the race, retry (إعادة المحاولة)
        }
    }

    public Optional<BigDecimal> balance(String accountId) {
        return Optional.ofNullable(balances.get(accountId));
    }

    /** Weakly consistent snapshot (لقطة متسقة للحالة في لحظة واحدة): fine for monitoring, not for accounting. */
    public BigDecimal totalApprox() {
        return balances.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public Map<String, BigDecimal> snapshot() {
        return Map.copyOf(balances);
    }

    private static void requirePositive(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) throw new IllegalArgumentException("amount must be positive");
    }

    public static final class InsufficientFundsException extends RuntimeException {
        public InsufficientFundsException(String id, BigDecimal balance, BigDecimal requested) {
            super(id + ": balance " + balance + " < " + requested);
            System.out.println(id + ": balance " + balance + " < " + requested);
        }
    }
}
