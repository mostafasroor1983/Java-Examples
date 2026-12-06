package module06.p13_maps;

import module06.p01_basics.Transaction;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Direction 2: {@code Map -> List} (the reverse). A map is not a stream source itself: pick one of three views.
 * <pre>
 *   map.keySet().stream()     -> Stream&lt;K&gt;
 *   map.values().stream()     -> Stream&lt;V&gt;
 *   map.entrySet().stream()   -> Stream&lt;Map.Entry&lt;K, V&gt;&gt;   (you need both key and value: the usual choice)
 * </pre>
 *
 * <p><b>Order:</b> the list comes out in the map's iteration order. HashMap order is unspecified, so either
 * start from a TreeMap/LinkedHashMap or {@code sorted(...)} the entries before collecting.
 *
 * <p><b>Convert entries into records early.</b> {@code Map.Entry<String, BigDecimal>} says nothing; a
 * {@code record Balance(String accountId, BigDecimal amount)} does, and is safe to keep (an entry from a
 * mutable map can be a live view of it).
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code Map.Entry.comparingByKey()} / {@code comparingByValue()}: comparators for entries;
 *       {@code comparingByValue(Comparator.reverseOrder())} sorts by value, largest first.</li>
 *   <li>{@code flatMap(e -> e.getValue().stream())}: flatten {@code Map<K, List<V>>} back into one list.</li>
 *   <li>{@code Stream.toList()} (Java 16): unmodifiable list; use {@code collect(toCollection(ArrayList::new))} to mutate.</li>
 * </ul>
 */
public final class MapToList {
    private MapToList() {
    }

    public record Balance(String accountId, BigDecimal amount) {
    }

    /** 1. Keys only: sorted account ids. */
    public static List<String> accountIds(Map<String, BigDecimal> balances) {
        return balances.keySet().stream().sorted().toList();
    }

    /** 2. Values only: all balances, smallest first. Values are not unique: a list keeps duplicates. */
    public static List<BigDecimal> amountsAscending(Map<String, BigDecimal> balances) {
        return balances.values().stream().sorted().toList();
    }

    /** 3. Entries -> records, ordered by key. The everyday "map to DTO list" conversion. */
    public static List<Balance> toBalances(Map<String, BigDecimal> balances) {
        return balances.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(e -> new Balance(e.getKey(), e.getValue()))
                .toList();
    }

    /** 4. Top-N by value (largest first), ties broken by key so the order is deterministic. */
    public static List<Balance> topN(Map<String, BigDecimal> balances, int n) {
        return balances.entrySet().stream()
                .sorted(Map.Entry.<String, BigDecimal>comparingByValue(Comparator.reverseOrder())
                        .thenComparing(Map.Entry.comparingByKey()))
                .limit(n)
                .map(e -> new Balance(e.getKey(), e.getValue()))
                .toList();
    }

    /** 5. Filter by value then return keys: accounts that are overdrawn (negative balance). */
    public static List<String> overdrawnAccounts(Map<String, BigDecimal> balances) {
        return balances.entrySet().stream()
                .filter(e -> e.getValue().signum() < 0)
                .map(Map.Entry::getKey)
                .sorted()
                .toList();
    }

    /** 6. Reverse of groupingBy: Map<K, List<V>> -> List<V> (flatten). Exactly undoes ListToMap.byAccount up to order. */
    public static List<Transaction> flatten(Map<String, List<Transaction>> byAccount) {
        return byAccount.values().stream()
                .flatMap(List::stream)
                .toList();
    }

    /** 7. Flatten but keep the key next to each value: Map<K, List<V>> -> "A:t1" lines. */
    public static List<String> flattenWithKey(Map<String, List<String>> idsByAccount) {
        return idsByAccount.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .flatMap(e -> e.getValue().stream().map(id -> e.getKey() + ":" + id))
                .toList();
    }

    /** 8. Map -> one String (report line). joining is a collector too. */
    public static String format(Map<String, BigDecimal> balances) {
        return balances.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(e -> e.getKey() + "=" + e.getValue().toPlainString())
                .collect(Collectors.joining(", ", "{", "}"));
    }

    /** 9. Map -> single value: total of all balances (reduce over values). */
    public static BigDecimal total(Map<String, BigDecimal> balances) {
        return balances.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** 10. Round trip: List -> Map (net per account) -> List (sorted balances). The shape of most report code. */
    public static List<Balance> netBalancesReport(List<Transaction> txs) {
        return toBalances(ListToMap.netByAccount(txs));
    }
}
