package module01.p13_misconceptions;

import java.util.ArrayList;
import java.util.List;

/**
 * Misconception 2: "A getter that returns my internal list is read-only."
 *
 * <p><b>Why it fails:</b> the caller receives the same {@code ArrayList} object the class uses internally, so
 * {@code getTransactions().clear()} wipes the statement and bypasses every rule in {@code record()}.
 *
 * <p><b>Fix:</b> return an unmodifiable view or a copy ({@code List.copyOf}), and only mutate through methods.
 *
 * <p><b>Takeaway:</b> anything mutable (قابل للتغيير بعد الإنشاء) you return is a back door into your object.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code List.copyOf(c)}: immutable (غير قابل للتغيير بعد الإنشاء) snapshot (لقطة متسقة للحالة في لحظة واحدة); throws on {@code add}/{@code clear}; rejects nulls.</li>
 *   <li>{@code Collections.unmodifiableList(l)}: read-only VIEW; still shows later internal changes.</li>
 * </ul>
 */
public final class M02LeakyGetters {
    private M02LeakyGetters() {
    }

    /** BAD: returns the internal list itself. */
    public static final class BadStatement {
        private final List<String> transactions = new ArrayList<>();

        public void record(String tx) {
            transactions.add(tx);
        }

        public List<String> getTransactions() {
            return transactions;
        }
    }

    /** GOOD: callers get a snapshot they cannot use to change the statement. */
    public static final class GoodStatement {
        private final List<String> transactions = new ArrayList<>();

        public void record(String tx) {
            transactions.add(tx);
        }

        public List<String> transactions() {
            return List.copyOf(transactions);
        }
    }
}
