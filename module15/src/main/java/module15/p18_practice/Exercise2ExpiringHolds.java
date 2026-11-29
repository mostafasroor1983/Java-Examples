package module15.p18_practice;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.Supplier;

/**
 * Exercise 2 (time-based state with an injected clock + ordered index) - expiring card authorisation holds (تفويض البطاقة: حجز المبلغ مؤقتاً قبل التحصيل).
 * Reference solution.
 *
 * <p>An authorisation places a hold on the cardholder's available balance. The merchant (التاجر) must capture it before it expires
 * (e.g. 7 days); otherwise {@link #sweep} releases it and the funds become available again. Holds are indexed by expiry
 * in a {@link TreeMap} so a sweep touches only expired holds ({@code headMap(now, true)}), not every hold. Capturing exactly
 * at the expiry instant is too late (expiry is inclusive). One lock guards all state, which is simple and correct for this
 * scale; partition by card for more throughput (الإنتاجية: عدد العمليات في وحدة الزمن).
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code BigDecimal.compareTo}: compares the value; {@code equals} also compares the scale ({@code 2.0} is not equal to {@code 2.00}).</li>
 *   <li>{@code signum()}: -1, 0 or 1; the clean test for negative / zero / positive amounts.</li>
 *   <li>{@code computeIfPresent(k, f)}: updates only an existing key; returning {@code null} removes it.</li>
 *   <li>{@code merge(k, v, fn)}: insert if absent, otherwise combine with the old value; ideal for counting and summing.</li>
 *   <li>{@code getOrDefault(k, d)}: the value, or {@code d} for a missing key (does not store {@code d}).</li>
 *   <li>{@code subMap}/{@code headMap}/{@code tailMap}: live views of a key range in a sorted map.</li>
 * </ul>
 */
public final class Exercise2ExpiringHolds {
    public enum CaptureResult { CAPTURED, EXPIRED, UNKNOWN_HOLD }

    private record Hold(String holdId, String card, BigDecimal amount, Instant expiresAt) { }

    private record ExpiryKey(Instant expiresAt, String holdId) implements Comparable<ExpiryKey> {
        public int compareTo(ExpiryKey o) {
            int c = expiresAt.compareTo(o.expiresAt);
            return c != 0 ? c : holdId.compareTo(o.holdId);
        }
    }

    private final Supplier<Instant> clock;
    private final Duration holdDuration;
    private final Map<String, Hold> holds = new HashMap<>();
    private final NavigableMap<ExpiryKey, Hold> byExpiry = new TreeMap<>();
    private final Map<String, BigDecimal> heldByCard = new HashMap<>();

    public Exercise2ExpiringHolds(Supplier<Instant> clock, Duration holdDuration) {
        this.clock = Objects.requireNonNull(clock);
        this.holdDuration = Objects.requireNonNull(holdDuration);
    }

    public synchronized void authorise(String holdId, String card, BigDecimal amount) {
        if (amount.signum() <= 0) throw new IllegalArgumentException("amount must be positive");
        if (holds.containsKey(holdId)) throw new IllegalStateException("duplicate hold " + holdId);
        Hold h = new Hold(holdId, card, amount, clock.get().plus(holdDuration));
        holds.put(holdId, h);
        byExpiry.put(new ExpiryKey(h.expiresAt(), holdId), h);
        heldByCard.merge(card, amount, BigDecimal::add);
    }

    public synchronized CaptureResult capture(String holdId) {
        Hold h = holds.get(holdId);
        if (h == null) return CaptureResult.UNKNOWN_HOLD;
        if (!clock.get().isBefore(h.expiresAt())) {
            remove(h); // expired: release instead of capturing
            return CaptureResult.EXPIRED;
        }
        remove(h); // captured: the hold is converted into a real debit (قيد خصم من الحساب) elsewhere
        return CaptureResult.CAPTURED;
    }

    /** Releases every expired hold; returns the released hold ids in expiry order. */
    public synchronized List<String> sweep() {
        List<String> released = new ArrayList<>();
        var expired = byExpiry.headMap(new ExpiryKey(clock.get(), "￿"), true);
        for (Hold h : new ArrayList<>(expired.values())) {
            remove(h);
            released.add(h.holdId());
        }
        return released;
    }

    public synchronized BigDecimal heldAmount(String card) {
        return heldByCard.getOrDefault(card, BigDecimal.ZERO);
    }

    private void remove(Hold h) {
        holds.remove(h.holdId());
        byExpiry.remove(new ExpiryKey(h.expiresAt(), h.holdId()));
        heldByCard.computeIfPresent(h.card(), (c, v) -> {
            BigDecimal next = v.subtract(h.amount());
            return next.signum() == 0 ? null : next;
        });
    }
}
