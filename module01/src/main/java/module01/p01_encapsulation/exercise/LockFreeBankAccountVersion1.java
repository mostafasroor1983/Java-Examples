package module01.p01_encapsulation.exercise;


import module01.p01_encapsulation.InsufficientFundsException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/*
* This version encapsulates both the balance and history into a single immutable (غير قابل للتغيير بعد الإنشاء) record (State).
* It guarantees transactional consistency:
* - the balance and the history log are always updated together as a single atomic unit.
*
* الإصدار الأول (Version 1):
*  يدمج الرصيد والسجل معا داخل كجل Record غير قابل للتعديل (Immutable) ويقوم بتحديثهما ككتلة واحدة عبر AtomicReference و CAS Loop لضمان التطابق التام.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code isBlank()} / {@code strip()} (Java 11): empty-or-whitespace check / Unicode-aware {@code trim()}.</li>
 *   <li>{@code BigDecimal.compareTo}: compares the value; {@code equals} also compares the scale ({@code 2.0} is not equal to {@code 2.00}).</li>
 *   <li>{@code signum()}: -1, 0 or 1; the clean test for negative / zero / positive amounts.</li>
 *   <li>{@code List.copyOf}/{@code Set.copyOf}/{@code Map.copyOf}: immutable copies; reject {@code null}s.</li>
 *   <li>{@code List.of}/{@code Set.of}/{@code Map.of}: immutable; no {@code null}s; {@code Set.of}/{@code Map.of} reject duplicates and have no fixed order.</li>
 *   <li>{@code compareAndSet(expected, new)}: updates only if the value is still {@code expected}; retry (إعادة المحاولة) in a loop (CAS).</li>
 * </ul>
 */
public final class LockFreeBankAccountVersion1 {

    /**
     * Immutable state container holding both balance and history.
     * Encapsulating both prevents race conditions (حالة تسابق: النتيجة تعتمد على توقيت الخيوط) where balance updates
     * outpace or desynchronize from transaction logs.
     */
    private record State(BigDecimal balance, List<String> history) {
        public State(BigDecimal balance, List<String> history) {
            this.balance = balance;
            // Defensive copy (نسخة دفاعية تمنع التعديل من الخارج) using List.copyOf ensures the inner list
            // cannot be mutated externally after state creation.
            this.history = List.copyOf(history);
        }
    }

    private final String accountId;
    private final AtomicReference<State> stateRef;

    public LockFreeBankAccountVersion1(String accountId, BigDecimal openingBalance) {
        if (accountId == null || accountId.isBlank()) {
            throw new IllegalArgumentException("accountId must not be blank");
        }
        if (openingBalance == null || openingBalance.signum() < 0) {
            throw new IllegalArgumentException("opening balance must be >= 0");
        }
        this.accountId = accountId;
        List<String> initialHistory = List.of("OPEN " + openingBalance);
        this.stateRef = new AtomicReference<>(new State(openingBalance, initialHistory));
    }

    public void deposit(BigDecimal amount) {
        requirePositive(amount);

        // CAS (Compare-And-Set (مقارنة ثم تبديل ذرّي)) Retry Loop:
        // Because multiple threads might modify the state concurrently,
        // we read the latest state, compute the new state, and try to swap it atomically.
        // If another thread modified 'stateRef' in the meantime, CAS fails and retries.
        while (true) {
            State current = stateRef.get();
            BigDecimal newBalance = current.balance.add(amount);

            // Create a new modifiable list from current history and append the entry
            List<String> newHistory = new ArrayList<>(current.history);
            newHistory.add("DEPOSIT " + amount);

            // Attempt atomic installation of the new state snapshot (لقطة متسقة للحالة في لحظة واحدة)
            if (stateRef.compareAndSet(current, new State(newBalance, newHistory))) {
                return;
            }
        }
    }

    public void withdraw(BigDecimal amount) {
        requirePositive(amount);

        while (true) {
            State current = stateRef.get();

            // Validation must happen inside the loop because balance can change
            // between iterations due to concurrent thread activity.
            if (current.balance.compareTo(amount) < 0) {
                throw new InsufficientFundsException(accountId, current.balance, amount);
            }

            BigDecimal newBalance = current.balance.subtract(amount);
            List<String> newHistory = new ArrayList<>(current.history);
            newHistory.add("WITHDRAW " + amount);

            if (stateRef.compareAndSet(current, new State(newBalance, newHistory))) {
                return;
            }
        }
    }

    public BigDecimal balance() {
        return stateRef.get().balance;
    }

    public String accountId() {
        return accountId;
    }

    public List<String> history() {
        return stateRef.get().history;
    }

    private static void requirePositive(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("amount must be positive");
        }
    }
}