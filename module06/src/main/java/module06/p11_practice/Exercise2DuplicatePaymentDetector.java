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
 * <p>Two payments are suspected duplicates when they have the same account, merchant (التاجر) and amount (compared by value, so
 * 10.0 and 10.00 match) and occur within a time window of each other. Typical cause: a customer double-tapping "pay" or
 * a client retrying (إعادة المحاولة) without an idempotency key (مفتاح عدم التكرار: يضمن تنفيذ الطلب مرة واحدة). Group by a normalised key, sort each group by time, and compare
 * neighbours. Output is deterministic (حتمي: النتيجة والترتيب نفسهما في كل تشغيل) (sorted by first payment id).
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code BigDecimal.compareTo}: compares the value; {@code equals} also compares the scale ({@code 2.0} is not equal to {@code 2.00}).</li>
 *   <li>{@code stripTrailingZeros()}: {@code 2.50} to {@code 2.5}; can produce {@code 1E+3}, print with {@code toPlainString()}.</li>
 *   <li>{@code List.copyOf}/{@code Set.copyOf}/{@code Map.copyOf}: immutable (غير قابل للتغيير بعد الإنشاء) copies; reject {@code null}s.</li>
 *   <li>{@code Comparator.comparing(key).thenComparing(...)}: build a comparator from key extractors.</li>
 *   <li>{@code Collectors.groupingBy(key, downstream)}: group into a map; pass a map factory if you need an order.</li>
 *   <li>{@code stream.toList()} (Java 16): an unmodifiable list ({@code Collectors.toList()} gives a mutable (قابل للتغيير بعد الإنشاء) one).</li>
 *   <li>{@code Duration.between(a, b)}: elapsed time between two instants.</li>
 * </ul>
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
