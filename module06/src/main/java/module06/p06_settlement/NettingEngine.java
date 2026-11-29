package module06.p06_settlement;

import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Multilateral netting (المقاصّة: حساب صافي المبالغ بين الأطراف), as done by clearing (المقاصّة قبل التسوية) houses and for intra-group settlement (التسوية: التحويل الفعلي للأموال بين الأطراف): instead of settling every gross
 * payment, compute each participant's NET position per currency and settle only the differences.
 * 10,000 gross payments between 5 banks collapse to at most 4 settlement transfers per currency.
 *
 * <p>Stream techniques: {@code flatMap} (one payment becomes two signed legs), nested {@code groupingBy} with
 * {@code TreeMap} factories (deterministic (حتمي: النتيجة والترتيب نفسهما في كل تشغيل) ordering for audit (التدقيق)), {@code reducing(ZERO, BigDecimal::add)} for exact sums
 * (never {@code mapToDouble().sum()}), and a zero-sum invariant (ثابت يجب أن يبقى صحيحاً دائماً) check per currency.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>Sequenced collections (Java 21): {@code getFirst()}, {@code getLast()}, {@code reversed()} on lists, deques and linked maps.</li>
 *   <li>{@code BigDecimal.compareTo}: compares the value; {@code equals} also compares the scale ({@code 2.0} is not equal to {@code 2.00}).</li>
 *   <li>{@code signum()}: -1, 0 or 1; the clean test for negative / zero / positive amounts.</li>
 *   <li>{@code removeIf(predicate)}: removes all matches safely in one pass (no ConcurrentModificationException).</li>
 *   <li>{@code List.copyOf}/{@code Set.copyOf}/{@code Map.copyOf}: immutable (غير قابل للتغيير بعد الإنشاء) copies; reject {@code null}s.</li>
 *   <li>{@code List.of}/{@code Set.of}/{@code Map.of}: immutable; no {@code null}s; {@code Set.of}/{@code Map.of} reject duplicates and have no fixed order.</li>
 *   <li>{@code ArrayDeque}: the default stack ({@code push}/{@code pop}) and queue ({@code offer}/{@code poll}); no {@code null}s.</li>
 *   <li>{@code Comparator.comparing(key).thenComparing(...)}: build a comparator from key extractors.</li>
 *   <li>{@code reversed()} flips the whole comparator chain so far; {@code reverseOrder()} gives descending natural order.</li>
 *   <li>{@code Collectors.groupingBy(key, downstream)}: group into a map; pass a map factory if you need an order.</li>
 * </ul>
 */
public final class NettingEngine {
    public record Payment(String payer, String payee, String currency, BigDecimal amount) {
        public Payment {
            Objects.requireNonNull(payer);
            Objects.requireNonNull(payee);
            Objects.requireNonNull(currency);
            Objects.requireNonNull(amount);
            if (amount.signum() <= 0) throw new IllegalArgumentException("gross payments must be positive");
            if (payer.equals(payee)) throw new IllegalArgumentException("self payment");
        }
    }

    public record Instruction(String from, String to, String currency, BigDecimal amount) {
    }

    private record Leg(String participant, String currency, BigDecimal signed) {
    }

    /** currency -> participant -> net position (positive = receives, negative = pays). Zero positions removed. */
    public Map<String, Map<String, BigDecimal>> netPositions(List<Payment> payments) {
        Map<String, Map<String, BigDecimal>> positions = payments.stream()
                .flatMap(p -> Stream.of(
                        new Leg(p.payer(), p.currency(), p.amount().negate()),
                        new Leg(p.payee(), p.currency(), p.amount())))
                .collect(Collectors.groupingBy(Leg::currency, TreeMap::new,
                        Collectors.groupingBy(Leg::participant, TreeMap::new,
                                Collectors.reducing(BigDecimal.ZERO, Leg::signed, BigDecimal::add))));

        positions.forEach((ccy, byParticipant) -> {
            BigDecimal sum = byParticipant.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
            if (sum.signum() != 0) throw new IllegalStateException("netting does not balance for " + ccy + ": " + sum);
            byParticipant.values().removeIf(v -> v.signum() == 0);
        });
        return positions;
    }

    /**
     * Greedy settlement: match the largest payer (الطرف الدافع) with the largest receiver until all positions are flat.
     * Produces at most (participants - 1) instructions per currency. Deterministic ordering for reproducibility.
     */
    public List<Instruction> settlementInstructions(List<Payment> payments) {
        List<Instruction> out = new ArrayList<>();
        netPositions(payments).forEach((ccy, positions) -> {
            Comparator<Map.Entry<String, BigDecimal>> bySize =
                    Comparator.comparing((Map.Entry<String, BigDecimal> e) -> e.getValue().abs()).reversed()
                            .thenComparing(Map.Entry::getKey);
            Deque<Map.Entry<String, BigDecimal>> payers = positions.entrySet().stream()
                    .filter(e -> e.getValue().signum() < 0).sorted(bySize)
                    .map(e -> Map.entry(e.getKey(), e.getValue().negate()))
                    .collect(Collectors.toCollection(ArrayDeque::new));
            Deque<Map.Entry<String, BigDecimal>> receivers = positions.entrySet().stream()
                    .filter(e -> e.getValue().signum() > 0).sorted(bySize)
                    .collect(Collectors.toCollection(ArrayDeque::new));
            while (!payers.isEmpty()) {
                var p = payers.poll();
                var r = receivers.poll();
                BigDecimal amt = p.getValue().min(r.getValue());
                out.add(new Instruction(p.getKey(), r.getKey(), ccy, amt));
                if (p.getValue().compareTo(amt) > 0) payers.addFirst(Map.entry(p.getKey(), p.getValue().subtract(amt)));
                if (r.getValue().compareTo(amt) > 0) receivers.addFirst(Map.entry(r.getKey(), r.getValue().subtract(amt)));
            }
        });
        return List.copyOf(out);
    }
}
