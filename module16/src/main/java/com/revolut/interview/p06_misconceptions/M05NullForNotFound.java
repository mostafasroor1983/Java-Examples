package com.revolut.interview.p06_misconceptions;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;

/**
 * Misconception 5: "Returning null for 'not found' is simple."
 *
 * <p><b>Why it fails:</b> {@code null} carries no reason and no type-level warning. The caller forgets to
 * check, and the {@code NullPointerException} appears elsewhere, e.g. inside the transfer after the debit (قيد خصم من الحساب)
 * already happened.
 *
 * <p><b>Fix:</b> make absence explicit: {@code Optional<Account>} for queries, or a specific exception
 * ({@code AccountNotFoundException}) for commands, validated BEFORE any state changes.
 *
 * <p><b>Takeaway:</b> validate everything first, then mutate (failure atomicity (الذرّية: تنفيذ العملية كوحدة لا تتجزأ)).
 */
public final class M05NullForNotFound {
    private M05NullForNotFound() {
    }

    /** BAD: looks up lazily and fails half-way. */
    public static void badTransfer(Map<String, BigDecimal> balances, String from, String to, BigDecimal amount) {
        balances.put(from, balances.get(from).subtract(amount));
        balances.put(to, balances.get(to).add(amount));         // NPE after the debit
    }

    public static Optional<BigDecimal> find(Map<String, BigDecimal> balances, String id) {
        return Optional.ofNullable(balances.get(id));
    }

    /** GOOD: all lookups and checks first; then the two updates. */
    public static void goodTransfer(Map<String, BigDecimal> balances, String from, String to, BigDecimal amount) {
        BigDecimal f = find(balances, from).orElseThrow(() -> new IllegalArgumentException("unknown account " + from));
        BigDecimal t = find(balances, to).orElseThrow(() -> new IllegalArgumentException("unknown account " + to));
        balances.put(from, f.subtract(amount));
        balances.put(to, t.add(amount));
    }
}
