package module06.p02_collectors;

import module06.p01_basics.Transaction;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Advanced downstream collectors: the second argument of {@code groupingBy} that decides what each group becomes.
 * This class covers the cheat-sheet rows that had no example elsewhere in the module:
 * {@code mapping + joining}, {@code filtering}, {@code flatMapping} and {@code averagingLong}.
 * (Already shown elsewhere: {@code mapping + toList} and {@code maxBy + collectingAndThen} in {@code p13_maps.ListToMap},
 * {@code teeing} per group in {@code p11_practice.Exercise1MonthlyCashflow}, nested grouping in {@link CollectorDemos}.)
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code Collectors.mapping(f, downstream)}: transform each element of the group, then hand it to {@code downstream}.</li>
 *   <li>{@code Collectors.joining(sep)}: as a downstream it turns each group into one String.</li>
 *   <li>{@code Collectors.filtering(pred, downstream)} (Java 9): drop elements <i>inside</i> each group; the key stays
 *       even when nothing passes. A {@code .filter()} before {@code groupingBy} removes the key completely.</li>
 *   <li>{@code Collectors.flatMapping(f, downstream)} (Java 9): each element gives a stream; all of them go into the group.</li>
 *   <li>{@code Collectors.averagingLong(f)}: the average as a {@code double}; fine for dashboards, never for money.</li>
 * </ul>
 */
public final class DownstreamCollectors {
    private DownstreamCollectors() {
    }

    // ------------------------------------------------------------------ mapping + joining

    /**
     * Each group becomes one String: account -> "t1,t2,t3" (e.g. a column in a CSV export).
     */
    public static Map<String, String> idsCsvByAccountOld(List<Transaction> txs) {
        return txs.stream().collect(Collectors.groupingBy(
                Transaction::accountId, TreeMap::new,
                Collectors.mapping(Transaction::id, Collectors.joining(","))));
    }

    public static Map<String, String> idsCsvByAccount(List<Transaction> txs) {
        return txs.stream()
                .collect(Collectors.groupingBy(Transaction::accountId, TreeMap::new,
                        Collectors.mapping(Transaction::id, Collectors.joining(","))));
    }
    // ------------------------------------------------------------------ filtering vs filter

    /**
     * GOOD for "every account, with its debits": filtering keeps accounts that have no debits, with an empty list.
     * A statement screen needs the account row even when it shows "no debits".
     */
    public static Map<String, List<String>> debitIdsPerAccountOld(List<Transaction> txs) {
        return txs.stream().collect(Collectors.groupingBy(
                Transaction::accountId, TreeMap::new,
                Collectors.filtering(Transaction::isDebit,
                        Collectors.mapping(Transaction::id, Collectors.toList()))));
    }

    public static Map<String, List<String>> debitIdsPerAccount(List<Transaction> txs) {
        return txs.stream()
                .collect(Collectors.groupingBy(Transaction::accountId,
                        Collectors.filtering(Transaction::isDebit, Collectors.mapping(Transaction::id, Collectors.toList()))));
    }

    /**
     * The other version: filter first, then group. Accounts with no debits disappear (no key at all).
     */
    public static Map<String, List<String>> debitIdsOnlyAccountsWithDebitsOld(List<Transaction> txs) {
        return txs.stream()
                .filter(Transaction::isDebit) // this is better approach.
                .collect(Collectors.groupingBy(
                        Transaction::accountId, TreeMap::new,
                        Collectors.mapping(Transaction::id, Collectors.toList())));
    }

    public static Map<String, List<String>> debitIdsOnlyAccountsWithDebits(List<Transaction> txs) {
        return txs.stream()
                .collect(Collectors.groupingBy(Transaction::accountId,
                        Collectors.filtering(Transaction::isDebit, Collectors.mapping(Transaction::id, Collectors.toList()))))
                .entrySet()
                .stream()
                .filter(entry -> entry.getValue().size() > 0)
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }


    // ------------------------------------------------------------------ flatMapping

    /**
     * A merchant uploads several batches; each batch holds several payments.
     */
    public record PaymentBatch(String merchant, List<Transaction> payments) {
        public PaymentBatch {
            payments = List.copyOf(payments);
        }
    }

    /**
     * merchant -> all payment ids across all its batches (one flat list per merchant, not a list of lists).
     */
    public static Map<String, List<String>> paymentIdsByMerchantOld(List<PaymentBatch> batches) {
        return batches.stream().collect(Collectors.groupingBy(
                PaymentBatch::merchant, TreeMap::new,
                Collectors.flatMapping(b -> b.payments().stream().map(Transaction::id), Collectors.toList())));
    }

    public static Map<String, List<String>> paymentIdsByMerchant(List<PaymentBatch> batches) {
        return batches.stream()
                .collect(Collectors.groupingBy(PaymentBatch::merchant,
                        Collectors.mapping(PaymentBatch::payments,
                                Collectors.flatMapping(List::stream, Collectors.mapping(Transaction::id, Collectors.toList())))));
    }

    /**
     * merchant -> distinct currencies across its batches. flatMapping works with any downstream (here a TreeSet).
     */
    public static Map<String, Set<String>> currenciesByMerchantOld(List<PaymentBatch> batches) {
        return batches.stream().collect(Collectors.groupingBy(
                PaymentBatch::merchant, TreeMap::new,
                Collectors.flatMapping(b -> b.payments().stream().map(Transaction::currency),
                        Collectors.toCollection(TreeSet::new))));
    }

    public static Map<String, Set<String>> currenciesByMerchant(List<PaymentBatch> batches) {
        return batches.stream()
                .collect(Collectors.groupingBy(PaymentBatch::merchant,
                        Collectors.mapping(PaymentBatch::payments,
                                Collectors.flatMapping(List::stream,
                                        Collectors.mapping(Transaction::currency, Collectors.toSet())))));
    }

    /**
     * Without flatMapping you get Map<String, List<List<...>>>; this is the shape you are avoiding.
     */
    public static Map<String, List<List<Transaction>>> nestedWithoutFlatMapping(List<PaymentBatch> batches) {
        return batches.stream().collect(Collectors.groupingBy(
                PaymentBatch::merchant, TreeMap::new,
                Collectors.mapping(PaymentBatch::payments, Collectors.toList())));
    }

    // ------------------------------------------------------------------ averagingLong

    /**
     * Average ticket size per account in minor units (cents), as a double, for a dashboard chart.
     * averagingLong always returns a double, and an empty group cannot happen inside groupingBy.
     */
    public static Map<String, Double> averageTicketCentsOld(List<Transaction> txs) {
        return txs.stream().collect(Collectors.groupingBy(
                Transaction::accountId, TreeMap::new,
                Collectors.averagingLong(t -> t.amount().abs().movePointRight(2).longValueExact())));
    }

    public static Map<String, Double> averageTicketCents(List<Transaction> txs) {
        return txs.stream()
                .collect(Collectors.groupingBy(Transaction::accountId,
                        Collectors.averagingDouble(transaction ->
                                transaction.amount().abs().movePointRight(2).doubleValue())));
    }

    /**
     * The money-safe version of the same number: exact BigDecimal sum / count with an explicit rounding mode.
     */
    public static Map<String, BigDecimal> averageTicketExactOld(List<Transaction> txs) {
        return txs.stream().collect(Collectors.groupingBy(
                Transaction::accountId, TreeMap::new,
                Collectors.teeing(
                        Collectors.reducing(BigDecimal.ZERO, t -> t.amount().abs(), BigDecimal::add),
                        Collectors.counting(),
                        (sum, count) -> sum.divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_EVEN))));
    }

    public static Map<String, BigDecimal> averageTicketExact(List<Transaction> txs) {

        return txs.stream()
                .collect(Collectors.groupingBy(Transaction::accountId, TreeMap::new,
                        Collectors.teeing(Collectors.reducing(BigDecimal.ZERO,
                                        transaction -> transaction.amount().abs(), BigDecimal::add),
                                Collectors.counting(), (sum, c) ->
                                        c == 0 ? BigDecimal.ZERO : sum.divide(new BigDecimal(c), 2, RoundingMode.HALF_EVEN)
                        )));
    }
}
