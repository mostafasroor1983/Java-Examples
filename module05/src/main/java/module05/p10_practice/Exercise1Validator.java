package module05.p10_practice;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Exercise 1 (generic functional interface (واجهة بدالة مجردة واحدة تُستخدم مع lambda) + PECS (المنتج extends والمستهلك super)) - composable validators. Reference solution.
 *
 * <p>A {@code Validator<T>} returns the list of error messages for a value (empty = valid). Validators compose:
 * {@code and} accumulates errors from both; {@code on(getter, fieldValidator)} lifts a validator of a FIELD type to the
 * enclosing type. Wildcards (حرف البدل ? في الأنواع العامة) make reuse possible: a {@code Validator<Object>} (e.g. notNull) or a
 * {@code Validator<CharSequence>} can validate a String field, because validators CONSUME values ({@code ? super}).
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code List.copyOf}/{@code Set.copyOf}/{@code Map.copyOf}: immutable (غير قابل للتغيير بعد الإنشاء) copies; reject {@code null}s.</li>
 *   <li>{@code List.of}/{@code Set.of}/{@code Map.of}: immutable; no {@code null}s; {@code Set.of}/{@code Map.of} reject duplicates and have no fixed order.</li>
 *   <li>{@code stream.toList()} (Java 16): an unmodifiable list ({@code Collectors.toList()} gives a mutable (قابل للتغيير بعد الإنشاء) one).</li>
 * </ul>
 */
@FunctionalInterface
public interface Exercise1Validator<T> {
    List<String> validate(T value);

    default Exercise1Validator<T> and(Exercise1Validator<? super T> other) {
        Objects.requireNonNull(other);
        return value -> {
            List<String> errors = new ArrayList<>(validate(value));
            errors.addAll(other.validate(value));
            return List.copyOf(errors);
        };
    }

    static <T> Exercise1Validator<T> of(Predicate<? super T> rule, String message) {
        return value -> rule.test(value) ? List.of() : List.of(message);
    }

    /** Lifts a validator for a field of type F into a validator for the enclosing type T, prefixing messages. */
    static <T, F> Exercise1Validator<T> on(String field, Function<? super T, ? extends F> getter, Exercise1Validator<? super F> v) {
        return value -> v.validate(getter.apply(value)).stream().map(m -> field + ": " + m).toList();
    }

    static Exercise1Validator<Object> notNull() {
        return of(Objects::nonNull, "is required");
    }

    static Exercise1Validator<CharSequence> maxLength(int n) {
        return of(s -> s == null || s.length() <= n, "max " + n + " characters");
    }
}
