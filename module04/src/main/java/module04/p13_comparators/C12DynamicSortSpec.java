package module04.p13_comparators;

import java.util.Comparator;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Lesson 12 (advanced): building a comparator at runtime from a user's sort request.
 *
 * <p>An API like {@code GET /payments?sort=merchant:asc,amount:desc} must turn text into a comparator:
 * <ol>
 *   <li><b>Allow-list the fields.</b> Map each public field name to a comparator. Never reflect on arbitrary field
 *       names (it leaks internals, and in SQL the same mistake is an ORDER BY injection).</li>
 *   <li><b>Compose left to right</b> with {@code thenComparing}, reversing each key on its own (lesson 4).</li>
 *   <li><b>Always end with a unique tie-breaker</b> ({@code id}). Without it, equal rows can swap places between
 *       requests and page 2 repeats or skips rows from page 1.</li>
 *   <li><b>Reject bad input</b> with a clear message instead of silently ignoring it.</li>
 * </ol>
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code Comparator.thenComparing(Comparator)}: append a whole comparator as the next tie-breaker.</li>
 *   <li>{@code String.split(",")}/{@code strip()}: parse the spec; {@code toLowerCase(Locale.ROOT)} for locale-safe matching.</li>
 *   <li>{@code Map.of(...)}: immutable (غير قابل للتغيير بعد الإنشاء) allow-list of sortable fields.</li>
 * </ul>
 */
public final class C12DynamicSortSpec {
    private C12DynamicSortSpec() {
    }

    private static final Map<String, Comparator<Payment>> SORTABLE = Map.of(
            "merchant", Comparator.comparing(Payment::merchant, String.CASE_INSENSITIVE_ORDER),
            "amount", Comparator.comparing(Payment::amount),
            "createdat", Comparator.comparing(Payment::createdAt),
            "status", Comparator.comparing(Payment::status));

    private static final Comparator<Payment> TIE_BREAKER = Comparator.comparingLong(Payment::id);

    /**
     * Parses {@code "field[:asc|desc],..."}. Blank spec = by id. Throws IllegalArgumentException on unknown fields,
     * unknown directions or a field repeated.
     */
    public static Comparator<Payment> parse(String spec) {
        Comparator<Payment> result = null;
        Set<String> seen = new HashSet<>();
        if (spec != null && !spec.isBlank()) {
            for (String part : spec.split(",")) {
                String[] fieldAndDir = part.strip().split(":", -1);
                String field = fieldAndDir[0].strip().toLowerCase(Locale.ROOT);
                String dir = fieldAndDir.length > 1 ? fieldAndDir[1].strip().toLowerCase(Locale.ROOT) : "asc";
                Comparator<Payment> key = SORTABLE.get(field);
                if (key == null) {
                    throw new IllegalArgumentException("cannot sort by '" + field + "'; allowed: " + SORTABLE.keySet());
                }
                if (fieldAndDir.length > 2 || !(dir.equals("asc") || dir.equals("desc"))) {
                    throw new IllegalArgumentException("bad direction in '" + part.strip() + "'; use asc or desc");
                }
                if (!seen.add(field)) {
                    throw new IllegalArgumentException("field sorted twice: " + field);
                }
                Comparator<Payment> directed = dir.equals("desc") ? key.reversed() : key;
                result = result == null ? directed : result.thenComparing(directed);
            }
        }
        return result == null ? TIE_BREAKER : result.thenComparing(TIE_BREAKER);
    }
}
