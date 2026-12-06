package module06.p02_collectors;

import module06.p01_basics.Transaction;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.BinaryOperator;
import java.util.function.Function;
import java.util.stream.Collector;
import java.util.stream.Collectors;

/**
 * groupingBy, partitioningBy, toMap (with merge!), joining, teeing, summarizing, custom Collector.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code BigDecimal.divide}: pass a scale and {@code RoundingMode}, otherwise {@code 1/3} throws {@code ArithmeticException}.</li>
 *   <li>{@code RoundingMode.HALF_EVEN}: banker's rounding (تقريب المصرفيين: التعادل يذهب للرقم الزوجي), ties go to the even digit (no upward bias).</li>
 *   <li>{@code BigDecimal.valueOf(double)}: uses the double's shortest text; {@code new BigDecimal(0.1)} keeps the binary error.</li>
 *   <li>{@code Collectors.groupingBy(key, downstream)}: group into a map; pass a map factory if you need an order.</li>
 *   <li>{@code Collectors.partitioningBy(pred)}: a {@code Map<Boolean, ...>} that always has both keys.</li>
 *   <li>{@code Collectors.toMap}: throws on duplicate keys unless you pass a merge function.</li>
 *   <li>{@code Collectors.teeing} (Java 12): two collectors in one pass, then combine the results.</li>
 *   <li>Downstream (الخدمة التالية التي نستدعيها) collectors ({@code counting}, {@code mapping}, {@code reducing}...): what to do with each group's values.</li>
 * </ul>
 */
public final class CollectorDemos {
    private CollectorDemos() {
    }

    public static Map<Transaction.Category, BigDecimal> spendByCategory(List<Transaction> txs) {
        return txs.stream()
                .filter(Transaction::isDebit)
                .collect(Collectors.groupingBy(Transaction::category, TreeMap::new,
                        Collectors.reducing(BigDecimal.ZERO, t -> t.amount().abs(), BigDecimal::add)));
    }

    public static Map<Boolean, List<Transaction>> debitsVsCredits(List<Transaction> txs) {
        return txs.stream()
                .collect(Collectors.partitioningBy(Transaction::isDebit));
    }

    /**
     * BAD: toMap without a merge function throws IllegalStateException on duplicate keys.
     */
    public static Map<String, BigDecimal> amountByAccountBad(List<Transaction> txs) {
        return txs.stream()
                .collect(Collectors.toMap(Transaction::accountId, Transaction::amount));
    }

    /**
     * GOOD: merge duplicates.
     */
    public static Map<String, BigDecimal> amountByAccount(List<Transaction> txs) {
        return txs.stream()
                .collect(Collectors.toMap(Transaction::accountId, Transaction::amount, BigDecimal::add));
    }

    public static String csvIds(List<Transaction> txs) {
        return txs.stream().map(Transaction::id).collect(Collectors.joining(",", "[", "]"));
    }

    /**
     * teeing (Java 12+): two collectors, one pass.
     */
    public static Optional<BigDecimal> averageAbsAmountOld(List<Transaction> txs) {
        return txs.stream().collect(Collectors.teeing(
                Collectors.reducing(BigDecimal.ZERO, t -> t.amount().abs(), BigDecimal::add),
                Collectors.counting(),
                (sum, count) -> count == 0 ? Optional.empty()
                        : Optional.of(sum.divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_EVEN))));
    }

    public static Optional<BigDecimal> averageAbsAmount2(List<Transaction> txs) {

        Double averageAsDouble = txs.stream()
                .map(transaction -> transaction.amount().abs().doubleValue())
                .collect(Collectors.averagingDouble(amount -> amount));

        BigDecimal average = new BigDecimal(averageAsDouble).setScale(2, RoundingMode.HALF_EVEN);
        if (average.compareTo(BigDecimal.ZERO) == 0) return Optional.empty();
        return Optional.of(average);
    }

    public static Optional<BigDecimal> averageAbsAmount(List<Transaction> txs) {
        BigDecimal sum = txs.stream()
                .map(transaction -> transaction.amount().abs())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (sum.compareTo(BigDecimal.ZERO) == 0) return Optional.empty();
        BigDecimal average = sum.divide(new BigDecimal(txs.size()), 2, RoundingMode.HALF_EVEN);
        return Optional.of(average);
    }

    public static Map<String, Long> countByAccount(List<Transaction> txs) {
        return txs.stream()
                .collect(Collectors.groupingBy(Transaction::accountId, Collectors.counting()));
    }

    /**
     * Nested grouping: account -> category -> count.
     */
    public static Map<String, Map<Transaction.Category, Long>> countByAccountAndCategoryOld(List<Transaction> txs) {
        return txs.stream().collect(Collectors.groupingBy(Transaction::accountId,
                Collectors.groupingBy(Transaction::category, Collectors.counting())));
    }

    public static Map<String, Map<Transaction.Category, Long>> countByAccountAndCategory(List<Transaction> txs) {
       return txs.stream()
                .collect(Collectors.groupingBy(Transaction::accountId,
                        Collectors.groupingBy(Transaction::category, Collectors.counting())));
    }


        /**
         * Custom collector: BigDecimal sum (there is no Collectors.summingBigDecimal).
         */
    public static <T> Collector<T, ?, BigDecimal> summingBigDecimal(Function<? super T, BigDecimal> mapper) {
        return Collector.of(
                () -> new BigDecimal[]{BigDecimal.ZERO},
                (acc, t) -> acc[0] = acc[0].add(mapper.apply(t)),
                (a, b) -> {
                    a[0] = a[0].add(b[0]);
                    return a;
                },
                acc -> acc[0]);
    }

    public static BinaryOperator<BigDecimal> max() {
        return BigDecimal::max;
    }
}
