package com.revolut.buildit.p09_practice;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Exercise 2 (Build It extension) - server-side FX quotes (عرض سعر صالح لفترة محددة): execute by id, single use, time-limited. Reference solution.
 *
 * <p>Follow-up to the forged-quote bug fixed in {@code CurrencyExchange}: never accept prices from the client. The server
 * stores each issued quote (terms + expiry) under an unguessable id and returns only the id and display values. Execution
 * takes the id: unknown ids, expired quotes and already-used quotes are rejected. "Use" is claimed atomically with
 * {@code ConcurrentHashMap.remove(id)}, so a double-tap or replay executes once. Expired quotes are purged.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code setScale(n, RoundingMode)}: fix the number of decimals; without a rounding mode (طريقة التقريب) it throws if digits would be lost.</li>
 *   <li>{@code signum()}: -1, 0 or 1; the clean test for negative / zero / positive amounts.</li>
 *   <li>{@code removeIf(predicate)}: removes all matches safely in one pass (no ConcurrentModificationException).</li>
 *   <li>{@code ConcurrentHashMap}: thread-safe (آمن عند الاستخدام من عدة خيوط معاً) map; use {@code compute}/{@code merge}/{@code putIfAbsent} for atomic updates, never get-then-put.</li>
 *   <li>{@code UUID.randomUUID()}: random 128-bit id ({@code nameUUIDFromBytes}: deterministic (حتمي: النتيجة والترتيب نفسهما في كل تشغيل) from input).</li>
 * </ul>
 */
public final class Exercise2QuoteBook {
    public record Quote(String id, String from, String to, BigDecimal sellAmount, BigDecimal buyAmount, Instant expiresAt) { }

    public enum Outcome { EXECUTED, UNKNOWN_QUOTE, EXPIRED, ALREADY_USED }

    public record Execution(Outcome outcome, BigDecimal buyAmount) { }

    private final Map<String, Quote> open = new ConcurrentHashMap<>();
    private final Map<String, Boolean> used = new ConcurrentHashMap<>();
    private final Supplier<Instant> clock;
    private final Duration validity;

    public Exercise2QuoteBook(Supplier<Instant> clock, Duration validity) {
        this.clock = Objects.requireNonNull(clock);
        this.validity = Objects.requireNonNull(validity);
    }

    /** Issues a quote at the given rate; buy amount rounded DOWN (the house never gives away rounding). */
    public Quote issue(String from, String to, BigDecimal sellAmount, BigDecimal rate) {
        if (sellAmount.signum() <= 0 || rate.signum() <= 0) throw new IllegalArgumentException("amount and rate must be positive");
        Quote q = new Quote(UUID.randomUUID().toString(), from, to, sellAmount,
                sellAmount.multiply(rate).setScale(2, RoundingMode.DOWN), clock.get().plus(validity));
        open.put(q.id(), q);
        return q;
    }

    public Execution execute(String quoteId) {
        Quote q = open.remove(quoteId); // atomic claim: only one caller can get it
        if (q == null) {
            return new Execution(used.containsKey(quoteId) ? Outcome.ALREADY_USED : Outcome.UNKNOWN_QUOTE, BigDecimal.ZERO);
        }
        if (!clock.get().isBefore(q.expiresAt())) return new Execution(Outcome.EXPIRED, BigDecimal.ZERO);
        used.put(quoteId, Boolean.TRUE);
        return new Execution(Outcome.EXECUTED, q.buyAmount()); // the debit/credit of wallets would happen here
    }

    public int purgeExpired() {
        Instant now = clock.get();
        int before = open.size();
        open.values().removeIf(q -> !now.isBefore(q.expiresAt()));
        return before - open.size();
    }

    public int openQuotes() {
        return open.size();
    }
}
