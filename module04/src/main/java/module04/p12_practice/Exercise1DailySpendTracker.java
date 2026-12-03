package module04.p12_practice;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Exercise 1 (ConcurrentHashMap atomic compound updates) - per-card daily spend limit. Reference solution.
 *
 * <p>Many authorisation threads check "spent today + amount <= limit" and then record the spend. Doing that with
 * {@code get} + {@code put} lets two threads both pass the check and overspend. A single {@code compute} call makes
 * check-and-update atomic per (card, day) key. Old days are purged so the map does not grow forever.
 *
 * <p>Scope: one JVM. Several authorisation nodes need the limit in one authoritative store (see module04 docs).
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code BigDecimal.compareTo}: compares the value; {@code equals} also compares the scale ({@code 2.0} is not equal to {@code 2.00}).</li>
 *   <li>{@code signum()}: -1, 0 or 1; the clean test for negative / zero / positive amounts.</li>
 *   <li>{@code computeIfPresent(k, f)}: updates only an existing key; returning {@code null} removes it.</li>
 *   <li>{@code compute(k, (key, old) -> new)}: read-modify-write of one entry (atomic on ConcurrentHashMap); {@code null} removes.</li>
 *   <li>{@code getOrDefault(k, d)}: the value, or {@code d} for a missing key (does not store {@code d}).</li>
 *   <li>{@code removeIf(predicate)}: removes all matches safely in one pass (no ConcurrentModificationException).</li>
 *   <li>{@code ConcurrentHashMap}: thread-safe (آمن عند الاستخدام من عدة خيوط معاً) map; use {@code compute}/{@code merge}/{@code putIfAbsent} for atomic updates, never get-then-put.</li>
 * </ul>
 */
public final class Exercise1DailySpendTracker {
    public record CardDay(String cardToken, LocalDate day) { }

    private final ConcurrentHashMap<CardDay, BigDecimal> spent = new ConcurrentHashMap<>();
    private final BigDecimal dailyLimit;

    public Exercise1DailySpendTracker(BigDecimal dailyLimit) {
        if (dailyLimit.signum() <= 0) throw new IllegalArgumentException("limit must be positive");
        this.dailyLimit = dailyLimit;
    }

    /** @return true if authorised (and recorded); false if it would exceed the daily limit (nothing recorded). */
    public boolean tryAuthorise(String cardToken, LocalDate day, BigDecimal amount) {
        Objects.requireNonNull(cardToken);
        if (amount.signum() <= 0) throw new IllegalArgumentException("amount must be positive");
        boolean[] approved = {false};
        spent.compute(new CardDay(cardToken, day), (k, current) -> {
            BigDecimal base = current == null ? BigDecimal.ZERO : current;
            BigDecimal next = base.add(amount);
            if (next.compareTo(dailyLimit) > 0) return current; // unchanged (null keeps the key absent)
            approved[0] = true;
            return next;
        });
        return approved[0];
    }

    /** Reversal (عكس القيد بقيد مقابل بدلاً من حذفه) of an earlier authorisation; never goes below zero. */
    public void release(String cardToken, LocalDate day, BigDecimal amount) {
        spent.computeIfPresent(new CardDay(cardToken, day), (k, current) -> {
            BigDecimal next = current.subtract(amount);
            if (next.signum() < 0) throw new IllegalStateException("release exceeds recorded spend");
            return next.signum() == 0 ? null : next; // returning null removes the entry
        });
    }

    public BigDecimal spentOn(String cardToken, LocalDate day) {
        return spent.getOrDefault(new CardDay(cardToken, day), BigDecimal.ZERO);
    }

    /** Removes entries for days before {@code today}. */
    public int purgeBefore(LocalDate today) {
        int before = spent.size();
        spent.keySet().removeIf(k -> k.day().isBefore(today));
        return before - spent.size();
    }
}
