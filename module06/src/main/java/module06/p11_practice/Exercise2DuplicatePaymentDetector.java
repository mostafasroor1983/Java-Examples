package module06.p11_practice;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Exercise 2 (grouping by a composite record key + sorted windows) - suspected duplicate payments. Reference solution.
 *
 * <p>Two payments are suspected duplicates when they have the same account, merchant and amount (compared by value, so
 * 10.0 and 10.00 match) and occur within a time window of each other. Typical cause: a customer double-tapping "pay" or
 * a client retrying without an idempotency key. Group by a normalised key, sort each group by time, and compare
 * neighbours. Output is deterministic (sorted by first payment id).
 */
public final class Exercise2DuplicatePaymentDetector {
    private Exercise2DuplicatePaymentDetector() {
    }

    public record Payment(String id, String account, String merchant, BigDecimal amount, Instant at) { }

    public record SuspectedDuplicate(String firstId, String secondId, Duration gap) { }

    private record Key(String account, String merchant, BigDecimal normalisedAmount) { }

    public static List<SuspectedDuplicate> detect(List<Payment> payments, Duration window) {
        if (window.isNegative() || window.isZero()) throw new IllegalArgumentException("window must be positive");
        Map<Key, List<Payment>> groups = payments.stream().collect(Collectors.groupingBy(
                p -> new Key(p.account(), p.merchant(), p.amount().stripTrailingZeros())));
        List<SuspectedDuplicate> out = new ArrayList<>();
        for (List<Payment> group : groups.values()) {
            List<Payment> sorted = group.stream().sorted(Comparator.comparing(Payment::at).thenComparing(Payment::id)).toList();
            for (int i = 1; i < sorted.size(); i++) {
                Duration gap = Duration.between(sorted.get(i - 1).at(), sorted.get(i).at());
                if (gap.compareTo(window) <= 0) out.add(new SuspectedDuplicate(sorted.get(i - 1).id(), sorted.get(i).id(), gap));
            }
        }
        out.sort(Comparator.comparing(SuspectedDuplicate::firstId));
        return List.copyOf(out);
    }
}
