package module04.p11_misconceptions;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Misconception 5: "ConcurrentHashMap is a drop-in replacement for a synchronized HashMap."
 *
 * <p><b>Reality:</b> the API looks the same, the semantics are not:
 * <ul>
 *   <li>CHM rejects {@code null} keys and values ({@code NullPointerException}). Code ported from HashMap that
 *   used {@code null} to mean "known, but no decision yet" breaks at runtime, often on a rare path.</li>
 *   <li>In {@code compute}/{@code merge}/{@code computeIfPresent}, returning {@code null} <b>deletes</b> the entry
 *   (HashMap does the same, but people rarely notice until it happens to a balance). A "do not store zero"
 *   remapping function makes a fully refunded account disappear, and the next posting (ترحيل: قيد يُسجَّل على حساب في الدفتر) fails with
 *   "unknown account".</li>
 * </ul>
 *
 * <p><b>Fix:</b> model states explicitly (an enum, not {@code null}); return {@code null} from a remapping
 * function only when deletion is the intended business outcome.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code computeIfPresent(k, f)}: updates only an existing key; returning {@code null} removes it.</li>
 *   <li>{@code merge(k, v, fn)}: insert if absent, otherwise combine with the old value; ideal for counting and summing.</li>
 *   <li>{@code putIfAbsent(k, v)}: inserts only if absent; returns the existing value, or {@code null} if it inserted.</li>
 *   <li>{@code ConcurrentHashMap}: thread-safe (آمن عند الاستخدام من عدة خيوط معاً) map; use {@code compute}/{@code merge}/{@code putIfAbsent} for atomic updates, never get-then-put.</li>
 *   <li>{@code Optional.ofNullable(x)}: empty if {@code x} is {@code null}.</li>
 * </ul>
 */
public final class M05NullSemantics {
    private M05NullSemantics() {
    }

    public enum KycStatus { PENDING, APPROVED, REJECTED }

    /** BAD: HashMap habit, "null = pending". Works on HashMap, throws on CHM. */
    public static final class BadKycStore {
        private final Map<String, KycStatus> statuses;

        public BadKycStore(boolean concurrent) {
            statuses = concurrent ? new ConcurrentHashMap<>() : new HashMap<>();
        }

        public void markPending(String customerId) {
            statuses.put(customerId, null);            // NPE on ConcurrentHashMap
        }

        public boolean isKnown(String customerId) {
            return statuses.containsKey(customerId);
        }
    }

    /** GOOD: the state is a value, so it works the same on every map. */
    public static final class GoodKycStore {
        private final Map<String, KycStatus> statuses = new ConcurrentHashMap<>();

        public void markPending(String customerId) {
            statuses.putIfAbsent(customerId, KycStatus.PENDING);
        }

        public Optional<KycStatus> status(String customerId) {
            return Optional.ofNullable(statuses.get(customerId));
        }
    }

    /** BAD: "don't store zero balances" deletes real accounts. */
    public static final class BadBalances {
        private final Map<String, Long> balances = new ConcurrentHashMap<>();

        public void open(String account, long cents) {
            balances.put(account, cents);
        }

        public void post(String account, long deltaCents) {
            if (!balances.containsKey(account)) {
                throw new IllegalArgumentException("unknown account " + account);
            }
            balances.merge(account, deltaCents, (a, b) -> a + b == 0 ? null : a + b); // null = REMOVE
        }

        public boolean exists(String account) {
            return balances.containsKey(account);
        }
    }

    /** GOOD: zero is a valid balance; deletion is an explicit, separate operation. */
    public static final class GoodBalances {
        private final Map<String, Long> balances = new ConcurrentHashMap<>();

        public void open(String account, long cents) {
            balances.put(account, cents);
        }

        public void post(String account, long deltaCents) {
            Long updated = balances.computeIfPresent(account, (k, v) -> v + deltaCents);
            if (updated == null) {
                throw new IllegalArgumentException("unknown account " + account); // atomic existence check
            }
        }

        public boolean exists(String account) {
            return balances.containsKey(account);
        }
    }
}
