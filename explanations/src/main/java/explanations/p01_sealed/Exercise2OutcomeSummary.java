package explanations.p01_sealed;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Exercise 2 (pattern matching over a list of sealed outcomes) - daily payment outcome summary. Reference solution.
 *
 * <p>Summarises a day's {@link PaymentOutcome}s: settled count and total, failures per {@link Failure.Reason} (EnumMap,
 * so the report order is stable), how many failures are retryable, and how many pending checks are overdue at
 * {@code now}. Written as one loop with a pattern switch, because it accumulates several results at once (a loop is
 * clearer than several streams here).
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>Record pattern (نمط السجل: فحص النوع وتفكيك الحقول معاً) (Java 21): {@code case Type(var a, var b) ->} checks the type and unpacks the record in one step.</li>
 *   <li>Pattern matching for switch (Java 21): {@code case Type t ->}; {@code when} adds a guard; no {@code default} needed for sealed types (تسلسل مختوم: الأنواع الفرعية محددة مسبقاً).</li>
 *   <li>{@code merge(k, v, fn)}: insert if absent, otherwise combine with the old value; ideal for counting and summing.</li>
 *   <li>{@code EnumMap}/{@code EnumSet}: compact, fast collections for enum keys.</li>
 * </ul>
 */
public final class Exercise2OutcomeSummary {
    private Exercise2OutcomeSummary() {
    }

    public record Summary(int settledCount, BigDecimal settledTotal, Map<Failure.Reason, Integer> failuresByReason,
                          int retryableFailures, int overduePending) { }

    public static Summary summarise(List<PaymentOutcome> outcomes, Instant now) {
        int settled = 0, retryable = 0, overdue = 0;
        BigDecimal total = BigDecimal.ZERO;
        Map<Failure.Reason, Integer> byReason = new EnumMap<>(Failure.Reason.class);
        for (PaymentOutcome o : outcomes) {
            switch (o) {
                case Success(var id, var amount, var auth, var at) -> {
                    settled++;
                    total = total.add(amount);
                }
                case Failure(var id, var reason, var canRetry) -> {
                    byReason.merge(reason, 1, Integer::sum);
                    if (canRetry) retryable++;
                }
                case Pending(var id, var checkAfter) when !checkAfter.isAfter(now) -> overdue++;
                case Pending p -> { /* not due yet */ }
            }
        }
        return new Summary(settled, total, byReason, retryable, overdue);
    }
}
