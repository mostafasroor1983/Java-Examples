package module06.p13_maps;

import module06.p01_basics.Transaction;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.BinaryOperator;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Direction 1: {@code List -> Map}. Every way you will meet in an interview or code review, one method each.
 *
 * <p><b>The one decision that picks the collector:</b> how many values can a key have?
 * <pre>
 *   exactly one value per key (ids)            -> toMap(key, value)                       (throws on duplicates)
 *   many values, combine them into one          -> toMap(key, value, merge)  or  groupingBy(key, reducing/summing)
 *   many values, keep them all                  -> groupingBy(key)           -> Map&lt;K, List&lt;V&gt;&gt;
 *   only two keys: true / false                 -> partitioningBy(predicate) -> Map&lt;Boolean, ...&gt;
 * </pre>
 *
 * <p><b>The second decision:</b> what order does the reader need? {@code toMap}/{@code groupingBy} give a
 * {@code HashMap} (no order). Pass a map factory: {@code LinkedHashMap::new} (input order), {@code TreeMap::new}
 * (sorted keys), {@code () -> new EnumMap<>(Enum.class)} (enum keys, declaration order).
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code Collectors.toMap(k, v)}: one value per key; {@code IllegalStateException: Duplicate key} otherwise,
 *       {@code NullPointerException} if a value is null.</li>
 *   <li>{@code Collectors.toMap(k, v, merge)}: {@code merge(old, new)} decides what a duplicate means.</li>
 *   <li>{@code Collectors.toMap(k, v, merge, mapFactory)}: as above, and you choose the map type.</li>
 *   <li>{@code Collectors.toUnmodifiableMap}: read-only result, also rejects null keys and values.</li>
 *   <li>{@code Function.identity()}: "the element itself", for {@code Map<Id, Element>} lookups.</li>
 *   <li>{@code Collectors.groupingBy(k, factory, downstream)}: downstream = what to do with each group
 *       ({@code toList}, {@code counting}, {@code mapping}, {@code reducing}, {@code maxBy}, {@code collectingAndThen}).</li>
 *   <li>{@code BinaryOperator.maxBy(comparator)}: a merge function that keeps the bigger of two values.</li>
 *   <li>{@code Map.entry(k, v)}: an immutable pair, handy inside {@code flatMap} when one element yields several keys.</li>
 * </ul>
 */
public final class ListToMap {
    private ListToMap() {
    }

    // ------------------------------------------------------------------ one value per key

    /** 1. Lookup table: id -> transaction. Ids are unique, so the 2-arg toMap is correct (a duplicate is a bug: fail loudly). */
    public static Map<String, Transaction> indexById(List<Transaction> txs) {
        return txs.stream().collect(Collectors.toMap(Transaction::id, Function.identity()));
    }

    /** 2. id -> amount, keeping the input order (LinkedHashMap) so a statement prints in the order received. */
    public static Map<String, BigDecimal> amountByIdInInputOrder(List<Transaction> txs) {
        return txs.stream().collect(Collectors.toMap(
                Transaction::id,
                Transaction::amount,
                (a, b) -> {
                    throw new IllegalStateException("duplicate id"); // the 4-arg form forces a merge; ids must be unique
                },
                LinkedHashMap::new));
    }

    /** 3. Read-only lookup: callers cannot put/remove. Same duplicate rule as toMap. */
    public static Map<String, String> currencyByAccount(List<Transaction> txs) {
        return txs.stream()
                .collect(Collectors.toUnmodifiableMap(Transaction::accountId, Transaction::currency, (first, second) -> first));
    }

    // ------------------------------------------------------------------ many values per key, combine them

    /** 4a. Merge = sum. Net amount per account, accounts sorted (TreeMap). */
    public static Map<String, BigDecimal> netByAccount(List<Transaction> txs) {
        return txs.stream().collect(Collectors.toMap(
                Transaction::accountId, Transaction::amount, BigDecimal::add, TreeMap::new));
    }

    /** 4b. The same result with groupingBy + reducing. Prefer this when the "value" needs a downstream collector. */
    public static Map<String, BigDecimal> netByAccountGrouping(List<Transaction> txs) {
        return txs.stream().collect(Collectors.groupingBy(
                Transaction::accountId, TreeMap::new,
                Collectors.reducing(BigDecimal.ZERO, Transaction::amount, BigDecimal::add)));
    }

    /** 5. Merge = keep first. First transaction date seen per account (input order decides). */
    public static Map<String, LocalDate> firstSeenDateByAccount(List<Transaction> txs) {
        return txs.stream().collect(Collectors.toMap(
                Transaction::accountId, Transaction::date, (first, later) -> first, TreeMap::new));
    }

    /** 6. Merge = keep the max. Latest transaction per account with BinaryOperator.maxBy. */
    public static Map<String, Transaction> latestByAccount(List<Transaction> txs) {
        Comparator<Transaction> byDateThenId = Comparator.comparing(Transaction::date).thenComparing(Transaction::id);
        return txs.stream().collect(Collectors.toMap(
                Transaction::accountId, Function.identity(), BinaryOperator.maxBy(byDateThenId), TreeMap::new));
    }

    /**
     * 6b. The same with groupingBy + maxBy. maxBy returns Optional (an empty group is possible in theory),
     * so collectingAndThen unwraps it. toMap + maxBy (above) is shorter; know both.
     */
    public static Map<String, Transaction> latestByAccountGrouping(List<Transaction> txs) {
        Comparator<Transaction> byDateThenId = Comparator.comparing(Transaction::date).thenComparing(Transaction::id);
        return txs.stream().collect(Collectors.groupingBy(
                Transaction::accountId, TreeMap::new,
                Collectors.collectingAndThen(Collectors.maxBy(byDateThenId), opt -> opt.orElseThrow())));
    }

    // ------------------------------------------------------------------ many values per key, keep them all

    /** 7. Map<K, List<V>>: transactions per account. The most common groupingBy. */
    public static Map<String, List<Transaction>> byAccount(List<Transaction> txs) {
        return txs.stream().collect(Collectors.groupingBy(Transaction::accountId, TreeMap::new, Collectors.toList()));
    }

    /** 8. Map<K, List<V'>>: keep only ids, not whole transactions (mapping downstream). */
    public static Map<String, List<String>> idsByAccount(List<Transaction> txs) {
        return txs.stream().collect(Collectors.groupingBy(
                Transaction::accountId, TreeMap::new, Collectors.mapping(Transaction::id, Collectors.toList())));
    }

    /** 9. Map<K, Set<V'>>: distinct, sorted currencies used per account. */
    public static Map<String, Set<String>> currenciesByAccount(List<Transaction> txs) {
        return txs.stream().collect(Collectors.groupingBy(
                Transaction::accountId, TreeMap::new,
                Collectors.mapping(Transaction::currency, Collectors.toCollection(TreeSet::new))));
    }

    /** 10. Enum keys: EnumMap is the fastest map for them and iterates in declaration order. */
    public static Map<Transaction.Category, Long> countByCategory(List<Transaction> txs) {
        return txs.stream().collect(Collectors.groupingBy(
                Transaction::category, () -> new EnumMap<>(Transaction.Category.class), Collectors.counting()));
    }

    /** 11. Two levels: currency -> account -> net. Nested groupingBy, both levels sorted. */
    public static Map<String, Map<String, BigDecimal>> netByCurrencyThenAccount(List<Transaction> txs) {
        return txs.stream().collect(Collectors.groupingBy(
                Transaction::currency, TreeMap::new,
                Collectors.groupingBy(Transaction::accountId, TreeMap::new,
                        Collectors.reducing(BigDecimal.ZERO, Transaction::amount, BigDecimal::add))));
    }

    /** 12. Record as a composite key (better than "A|2024-03-02" strings): spend per account per day. */
    public record AccountDay(String accountId, LocalDate date) {
    }

    public static Map<AccountDay, BigDecimal> debitsByAccountDay(List<Transaction> txs) {
        return txs.stream()
                .filter(Transaction::isDebit)
                .collect(Collectors.groupingBy(
                        t -> new AccountDay(t.accountId(), t.date()),
                        () -> new TreeMap<>(Comparator.comparing(AccountDay::accountId).thenComparing(AccountDay::date)),
                        Collectors.reducing(BigDecimal.ZERO, t -> t.amount().abs(), BigDecimal::add)));
    }

    // ------------------------------------------------------------------ two buckets

    /** 13. partitioningBy always has both keys (true AND false), even when one side is empty. groupingBy would not. */
    public static Map<Boolean, List<String>> largeVsSmallIds(List<Transaction> txs, BigDecimal threshold) {
        return txs.stream().collect(Collectors.partitioningBy(
                t -> t.amount().abs().compareTo(threshold) >= 0,
                Collectors.mapping(Transaction::id, Collectors.toList())));
    }

    // ------------------------------------------------------------------ one element, several keys

    /**
     * 14. One element can belong to several keys: flatMap each element to (key, element) entries, then group.
     * Here: a transfer touches two accounts; build account -> transfer ids touching it.
     */
    public record Transfer(String id, String from, String to, BigDecimal amount) {
    }

    public static Map<String, List<String>> transferIdsByAccount(List<Transfer> transfers) {
        return transfers.stream()
                .flatMap(t -> Stream.of(Map.entry(t.from(), t.id()), Map.entry(t.to(), t.id())))
                .collect(Collectors.groupingBy(Map.Entry::getKey, TreeMap::new,
                        Collectors.mapping(Map.Entry::getValue, Collectors.toList())));
    }

    /** 15. The same idea with signed amounts: net position per account (payer -amount, payee +amount). */
    public static Map<String, BigDecimal> netPositions(List<Transfer> transfers) {
        return transfers.stream()
                .flatMap(t -> Stream.of(
                        Map.entry(t.from(), t.amount().negate()), Map.entry(t.to(), t.amount())))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, BigDecimal::add, TreeMap::new));
    }

    // ------------------------------------------------------------------ pitfall: null values

    /** BAD: toMap rejects null values with NullPointerException (HashMap would accept them; toMap uses merge()). */
    public static Map<String, String> referenceByIdBad(List<String> ids, Function<String, String> referenceOf) {
        return ids.stream().collect(Collectors.toMap(Function.identity(), referenceOf));
    }

    /** GOOD (if null really is meaningful): the 3-arg collect calls put(), which allows null values. */
    public static Map<String, String> referenceById(List<String> ids, Function<String, String> referenceOf) {
        return ids.stream().collect(HashMap::new, (m, id) -> m.put(id, referenceOf.apply(id)), HashMap::putAll);
    }
}
