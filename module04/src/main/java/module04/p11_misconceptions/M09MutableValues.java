package module04.p11_misconceptions;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Misconception 9: "The map is concurrent, so the objects stored in it are thread-safe (آمن عند الاستخدام من عدة خيوط معاً) too."
 *
 * <p><b>Reality:</b> CHM guarantees safe publication (نشر آمن: يرى الخيط الآخر الكائن مكتمل البناء) of the reference at {@code put} time and atomicity (الذرّية: تنفيذ العملية كوحدة لا تتجزأ) of its own
 * operations, nothing more. {@code map.get(id).balance += amount} is an unsynchronized read-modify-write on a plain
 * field: two deposits read the same old balance and one is lost, and without {@code volatile} or a lock another
 * thread may not even see the new value. The map is fine; the value is the race.
 *
 * <p><b>Fix:</b> store immutable (غير قابل للتغيير بعد الإنشاء) values and replace them atomically ({@code compute}/{@code merge}), or store
 * values that are themselves thread-safe ({@code AtomicLong}, {@code LongAdder}). Never mutate a value object (كائن قيمة: يُعرَّف بقيمته لا بهويته) in
 * place after it has been published to other threads.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code computeIfPresent(k, f)}: updates only an existing key; returning {@code null} removes it.</li>
 *   <li>{@code ConcurrentHashMap}: thread-safe map; use {@code compute}/{@code merge}/{@code putIfAbsent} for atomic updates, never get-then-put.</li>
 * </ul>
 */
public final class M09MutableValues {
    private M09MutableValues() {
    }

    /** A mutable (قابل للتغيير بعد الإنشاء) value: the classic mistake. */
    public static final class MutableAccount {
        long balanceCents;                             // plain field: no atomicity, no visibility guarantee

        MutableAccount(long balanceCents) {
            this.balanceCents = balanceCents;
        }
    }

    /** BAD: thread-safe map, unsafe value. */
    public static final class BadAccounts {
        private final Map<String, MutableAccount> accounts = new ConcurrentHashMap<>();

        public void open(String id, long cents) {
            accounts.put(id, new MutableAccount(cents));
        }

        public void deposit(String id, long cents, Runnable betweenReadAndWrite) {
            MutableAccount a = accounts.get(id);
            long current = a.balanceCents;             // read
            betweenReadAndWrite.run();                  // another deposit reads the same value here
            a.balanceCents = current + cents;          // write: overwrites the other deposit
        }

        public long balance(String id) {
            return accounts.get(id).balanceCents;
        }
    }

    /** Immutable value: a new instance per change. */
    public record Account(String id, long balanceCents, long version) {
        Account deposit(long cents) {
            return new Account(id, balanceCents + cents, version + 1);
        }
    }

    /** GOOD: immutable values replaced atomically per key. */
    public static final class GoodAccounts {
        private final Map<String, Account> accounts = new ConcurrentHashMap<>();

        public void open(String id, long cents) {
            accounts.put(id, new Account(id, cents, 0));
        }

        public void deposit(String id, long cents, Runnable beforeUpdate) {
            beforeUpdate.run();
            accounts.computeIfPresent(id, (k, a) -> a.deposit(cents)); // read-modify-write under the bin lock
        }

        public Account get(String id) {
            return accounts.get(id);
        }
    }
}
