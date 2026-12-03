package module04.p13_comparators;

import module04.p13_comparators.Payment.Status;

import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Lesson 7 (intermediate): business orders that are not alphabetical or numeric.
 *
 * <ul>
 *   <li><b>Enum declaration order.</b> Enums are Comparable by {@code ordinal()}, so {@code comparing(Payment::status)}
 *       sorts PENDING, PROCESSING, SETTLED, FAILED. Fine for a lifecycle, but reordering the constants silently
 *       changes every sort (and every stored ordinal).</li>
 *   <li><b>An explicit rank.</b> An operations screen wants FAILED first, then PENDING... Put the rank in an
 *       {@link EnumMap} (or an enum field) so the order is written down where it is used.</li>
 *   <li><b>"Preferred values first, the rest alphabetically".</b> The tempting
 *       {@code comparingInt(preferred::indexOf)} puts UNKNOWN values first, because {@code indexOf} returns -1.
 *       Rank unknown values after all known ones instead.</li>
 * </ul>
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code Enum.compareTo}: by ordinal (declaration order); {@code final}, can't be overridden.</li>
 *   <li>{@code EnumMap}: compact map keyed by an enum; iterates in declaration order.</li>
 *   <li>{@code Map.getOrDefault(k, d)}: the rank, or {@code d} for an unlisted value.</li>
 *   <li>{@code List.indexOf}: returns -1 when absent: a trap as a sort key.</li>
 * </ul>
 */
public final class C07CustomRankOrdering {
    private C07CustomRankOrdering() {
    }

    /** Lifecycle order = declaration order. */
    public static final Comparator<Payment> BY_LIFECYCLE = Comparator.comparing(Payment::status);

    private static final Map<Status, Integer> OPS_PRIORITY = new EnumMap<>(Map.of(
            Status.FAILED, 0,        // needs a human now
            Status.PENDING, 1,
            Status.PROCESSING, 2,
            Status.SETTLED, 3));     // nothing to do

    /** Operations queue: failures first, then the rest by the rank table; oldest first within a status. */
    public static final Comparator<Payment> OPS_QUEUE = Comparator
            .comparingInt((Payment p) -> OPS_PRIORITY.get(p.status()))
            .thenComparing(Payment::createdAt);

    /** BAD: currencies not in the list get index -1 and jump to the top. */
    public static Comparator<String> preferredFirstBroken(List<String> preferred) {
        return Comparator.comparingInt(preferred::indexOf);
    }

    /** GOOD: listed values in the given order, then everything else alphabetically. */
    public static Comparator<String> preferredFirst(List<String> preferred) {
        Map<String, Integer> rank = new HashMap<>();
        for (int i = 0; i < preferred.size(); i++) {
            rank.putIfAbsent(preferred.get(i), i);
        }
        int unknown = preferred.size();
        return Comparator.<String>comparingInt(v -> rank.getOrDefault(v, unknown))
                .thenComparing(Comparator.naturalOrder());
    }
}
