package module06.p01_basics;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * filter / map / flatMap / sorted / distinct / limit / reduce / findFirst / anyMatch.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>Sequenced collections (Java 21): {@code getFirst()}, {@code getLast()}, {@code reversed()} on lists, deques and linked maps.</li>
 *   <li>{@code BigDecimal.compareTo}: compares the value; {@code equals} also compares the scale ({@code 2.0} is not equal to {@code 2.00}).</li>
 *   <li>{@code Comparator.comparing(key).thenComparing(...)}: build a comparator from key extractors.</li>
 *   <li>{@code reversed()} flips the whole comparator chain so far; {@code reverseOrder()} gives descending natural order.</li>
 *   <li>{@code Map.Entry.comparingByValue()}: comparators for sorting map entries.</li>
 *   <li>{@code Collectors.groupingBy(key, downstream)}: group into a map; pass a map factory if you need an order.</li>
 *   <li>Downstream (الخدمة التالية التي نستدعيها) collectors ({@code counting}, {@code mapping}, {@code reducing}...): what to do with each group's values.</li>
 *   <li>{@code stream.toList()} (Java 16): an unmodifiable list ({@code Collectors.toList()} gives a mutable (قابل للتغيير بعد الإنشاء) one).</li>
 *   <li>{@code reduce(identity, op)}: the identity must be neutral and {@code op} associative (تجميعي: طريقة تجميع العمليات لا تغيّر النتيجة) (required for parallel).</li>
 *   <li>{@code flatMap}: map each element to a stream (or Optional) and flatten the results.</li>
 * </ul>
 */
public final class StreamBasics {
    private StreamBasics() {
    }

    public static List<Transaction> debitsOver(List<Transaction> txs, BigDecimal threshold) {
        return txs.stream()
                .filter(Transaction::isDebit)
                .filter(t -> t.amount().abs().compareTo(threshold) > 0)
                .sorted(Comparator.comparing(Transaction::amount)) // most negative first
                .collect(Collectors.toList());
    }

    public static Set<String> currenciesUsed(List<Transaction> txs) {
        return txs.stream()
                .map(Transaction::currency)
                .collect(Collectors.toCollection(TreeSet::new));
    }

    /**
     * reduce with identity: BigDecimal sums must never use double.
     */
    public static BigDecimal net(List<Transaction> txs) {
        return txs.stream().map(Transaction::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public static Optional<Transaction> largestCredit(List<Transaction> txs) {
        return txs.stream()
                .filter(t -> !t.isDebit())
                .max(Comparator.comparing(Transaction::amount));
    }

    /**
     * flatMap: accounts -> their transactions.
     */
    public static List<String> allIds(List<List<Transaction>> perAccount) {
        return perAccount.stream()
                .flatMap(List::stream)
                .map(Transaction::id)
                .collect(Collectors.toList());
    }

    public static boolean anyFxToday(List<Transaction> txs, LocalDate today) {
        return txs.stream()
                .anyMatch(t -> t.category() == Transaction.Category.FX && t.date().equals(today));
    }

    /**
     * Primitive streams avoid boxing (تغليف القيم الأولية في كائنات وفكها).
     */
    public static int sumOfSquares(int n) {
        return IntStream.rangeClosed(1, n).map(i -> i * i).sum();
    }

    public static List<String> topNAccountsByVolumeOld(List<Transaction> txs, int n) {
        return txs.stream()
                .collect(Collectors.groupingBy(Transaction::accountId,
                        Collectors.reducing(BigDecimal.ZERO, t -> t.amount().abs(), BigDecimal::add)))
                .entrySet().stream()
                .sorted(java.util.Map.Entry.<String, BigDecimal>comparingByValue().reversed()
                        .thenComparing(java.util.Map.Entry.comparingByKey()))
                .limit(n)
                .map(java.util.Map.Entry::getKey)
                .collect(Collectors.toList());
    }

    public static List<String> topNAccountsByVolume(List<Transaction> txs, int n) {
        Map<String, BigDecimal> map = txs.stream()
                .collect(Collectors.groupingBy(Transaction::accountId,
                        Collectors.reducing(BigDecimal.ZERO, t -> t.amount().abs(), BigDecimal::add)));

        Comparator<Map.Entry<String, BigDecimal>> comparator = Map.Entry.<String, BigDecimal>comparingByValue()
                .reversed()
                .thenComparing(Map.Entry.comparingByKey());

        return map.entrySet()
                .stream()
                .sorted(comparator)
                .map(Map.Entry::getKey)
                .limit(2)
                .toList();

    }

    public static Stream<String> idsAsStream(List<Transaction> txs) {
        return txs.stream().map(Transaction::id);
    }
}
