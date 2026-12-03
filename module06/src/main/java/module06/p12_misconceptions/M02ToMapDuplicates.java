package module06.p12_misconceptions;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Misconception 2: "Collectors.toMap keeps the last value when keys repeat, like Map.put."
 *
 * <p><b>Why it fails:</b> the two-argument {@code toMap} throws {@code IllegalStateException: Duplicate key}.
 * It works in every test with unique merchants (التاجر) and crashes the first day a merchant has two payments.
 *
 * <p><b>Fix:</b> say what a duplicate means with the three-argument form (here: add the amounts), or use
 * {@code groupingBy} when you want all values.
 *
 * <p><b>Takeaway:</b> every {@code toMap} needs an answer to "what if two elements have the same key?".
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code toMap(keyFn, valueFn, mergeFn, mapFactory)}: {@code mergeFn} combines values for the same key;
 *       {@code mapFactory} picks the map type (e.g. {@code TreeMap::new} for sorted output).</li>
 * </ul>
 */
public final class M02ToMapDuplicates {
    private M02ToMapDuplicates() {
    }

    public record Payment(String merchant, BigDecimal amount) {
    }

    /** BAD. */
    public static Map<String, BigDecimal> badTotals(List<Payment> payments) {
        return payments.stream().collect(Collectors.toMap(Payment::merchant, Payment::amount));
    }

    /** GOOD: duplicates are summed; output sorted by merchant. */
    public static Map<String, BigDecimal> goodTotals(List<Payment> payments) {
        return payments.stream().collect(Collectors.toMap(
                Payment::merchant, Payment::amount, BigDecimal::add, TreeMap::new));
    }
}
