package module06.p13_maps;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Direction 3: {@code Map -> Map}. Pattern: {@code entrySet().stream()} -> filter/map entries -> {@code toMap} or
 * {@code groupingBy} back into a map. Plus the plain {@code Map} methods that often beat a stream.
 *
 * <p><b>Rule of thumb:</b> building a NEW map -> stream. Changing the map IN PLACE ->
 * {@code replaceAll}, {@code merge}, {@code computeIfAbsent}, {@code removeIf} on {@code entrySet()/values()}.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code Map.merge(k, v, fn)}: put if absent, else put {@code fn(old, v)}; the loop version of a toMap merge.</li>
 *   <li>{@code Map.computeIfAbsent(k, f)}: get or create; the loop version of {@code groupingBy}.</li>
 *   <li>{@code Map.replaceAll((k, v) -> v')}: transform all values in place.</li>
 *   <li>{@code map.entrySet().removeIf(pred)} / {@code map.values().removeIf(pred)}: filter in place.</li>
 *   <li>{@code Stream.concat(a, b)}: join two entry streams before merging maps.</li>
 * </ul>
 */
public final class MapToMap {
    private MapToMap() {
    }

    /** 1. Filter entries: keep balances at or above a minimum. TreeMap keeps the output sorted. */
    public static Map<String, BigDecimal> atLeast(Map<String, BigDecimal> balances, BigDecimal min) {
        return balances.entrySet().stream()
                .filter(e -> e.getValue().compareTo(min) >= 0)
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (a, b) -> a, TreeMap::new));
    }

    /** 2. Transform values, keep keys: convert every balance with an FX rate, rounded to cents. */
    public static Map<String, BigDecimal> convert(Map<String, BigDecimal> balances, BigDecimal rate) {
        return balances.entrySet().stream()
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        e -> e.getValue().multiply(rate).setScale(2, RoundingMode.HALF_EVEN),
                        (a, b) -> a,
                        TreeMap::new));
    }

    /** 3. Transform keys: normalise account ids. Two keys can collapse into one, so a merge is REQUIRED here. */
    public static Map<String, BigDecimal> normaliseKeys(Map<String, BigDecimal> balances) {
        return balances.entrySet().stream()
                .collect(Collectors.toMap(
                        e -> e.getKey().trim().toUpperCase(),
                        Map.Entry::getValue,
                        BigDecimal::add,
                        TreeMap::new));
    }

    /** 4a. Invert a one-to-one map (iban -> accountId becomes accountId -> iban). Throws if values repeat: correct for 1:1. */
    public static Map<String, String> invertOneToOne(Map<String, String> map) {
        return map.entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getValue, Map.Entry::getKey));
    }

    /** 4b. Invert a many-to-one map (account -> currency becomes currency -> accounts). groupingBy keeps all keys. */
    public static Map<String, List<String>> invertManyToOne(Map<String, String> currencyByAccount) {
        return currencyByAccount.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .collect(Collectors.groupingBy(Map.Entry::getValue, TreeMap::new,
                        Collectors.mapping(Map.Entry::getKey, Collectors.toList())));
    }

    /** 5. Merge two maps: balances from two ledgers, same account summed. */
    public static Map<String, BigDecimal> mergeSum(Map<String, BigDecimal> a, Map<String, BigDecimal> b) {
        return Stream.concat(a.entrySet().stream(), b.entrySet().stream())
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, BigDecimal::add, TreeMap::new));
    }

    /** 5b. The same merge without streams: copy a, then Map.merge each entry of b. Often clearer. */
    public static Map<String, BigDecimal> mergeSumLoop(Map<String, BigDecimal> a, Map<String, BigDecimal> b) {
        Map<String, BigDecimal> out = new TreeMap<>(a);
        b.forEach((k, v) -> out.merge(k, v, BigDecimal::add));
        return out;
    }

    /** 6. Sort a map by value: the result MUST be a LinkedHashMap (it remembers insertion order; HashMap would lose it). */
    public static LinkedHashMap<String, BigDecimal> sortedByValueDesc(Map<String, BigDecimal> balances) {
        return balances.entrySet().stream()
                .sorted(Map.Entry.<String, BigDecimal>comparingByValue(Comparator.reverseOrder())
                        .thenComparing(Map.Entry.comparingByKey()))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (x, y) -> x, LinkedHashMap::new));
    }

    /** 7. Aggregate the values of a grouped map: Map<K, List<V>> -> Map<K, V-summary> (count per key here). */
    public static Map<String, Integer> sizes(Map<String, List<String>> idsByAccount) {
        return idsByAccount.entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, e -> e.getValue().size(), (a, b) -> a, TreeMap::new));
    }

    /** 8. Flatten a nested map: currency -> account -> amount becomes "GBP/A" -> amount. */
    public static Map<String, BigDecimal> flattenNested(Map<String, Map<String, BigDecimal>> nested) {
        return nested.entrySet().stream()
                .flatMap(outer -> outer.getValue().entrySet().stream()
                        .map(inner -> Map.entry(outer.getKey() + "/" + inner.getKey(), inner.getValue())))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (a, b) -> a, TreeMap::new));
    }

    /** 9. In-place versions (no stream, no new map): convert values and drop zero balances. */
    public static void convertAndDropZerosInPlace(Map<String, BigDecimal> balances, BigDecimal rate) {
        balances.replaceAll((k, v) -> v.multiply(rate).setScale(2, RoundingMode.HALF_EVEN));
        balances.values().removeIf(v -> v.signum() == 0);
    }
}
