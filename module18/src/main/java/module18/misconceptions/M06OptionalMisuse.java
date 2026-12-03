package module18.misconceptions;

import java.util.List;
import java.util.Optional;

/**
 * Misconception 6 (EJ item 55): "Optional removes null problems everywhere, so use it for fields, parameters and
 * collections too."
 *
 * <p><b>Why it fails:</b> an {@code Optional} variable can itself be {@code null}, so callers must check two
 * levels; {@code Optional<List<T>>} gives three states ("null", "empty Optional", "empty list") for one idea;
 * {@code opt.get()} without a check is just a different NoSuchElementException.
 *
 * <p><b>Fix:</b> use {@code Optional} only as a RETURN type for "maybe one value". Return an empty collection for
 * "no items". Consume it with {@code map}/{@code orElse}/{@code orElseThrow}, not {@code get()}.
 *
 * <p><b>Takeaway:</b> Optional is a return-type signal, not a general null replacement.
 */
public final class M06OptionalMisuse {
    private M06OptionalMisuse() {
    }

    /** BAD: Optional of a collection; also returns null in one branch. */
    public static Optional<List<String>> badRecentPayments(String customer) {
        if (customer.isBlank()) {
            return null;                          // compiles
        }
        return customer.equals("new") ? Optional.empty() : Optional.of(List.of("p-1"));
    }

    /** GOOD: a collection is already "optional". */
    public static List<String> goodRecentPayments(String customer) {
        return customer.equals("new") || customer.isBlank() ? List.of() : List.of("p-1");
    }
}
