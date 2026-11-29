package module05.p10_practice;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/**
 * Exercise 2 (generic types and methods, bounded type parameters) - keyset pagination (تقسيم النتائج إلى صفحات). Reference solution.
 *
 * <p>Transaction history APIs page with a cursor (مؤشر يحدد موضع الصفحة التالية) ("give me 20 after key X"), not OFFSET, so pages stay stable when new
 * transactions arrive. {@code Page<T>} is a generic, immutable (غير قابل للتغيير بعد الإنشاء) page with a {@code map} that converts items (e.g. entity
 * to DTO) while keeping the cursor. {@code paginate} works for any item type T and any comparable key K extracted from it.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code List.copyOf}/{@code Set.copyOf}/{@code Map.copyOf}: immutable copies; reject {@code null}s.</li>
 *   <li>{@code subList(from, to)}: a view of part of the list, not a copy.</li>
 *   <li>{@code Comparator.comparing(key).thenComparing(...)}: build a comparator from key extractors.</li>
 *   <li>{@code stream.toList()} (Java 16): an unmodifiable list ({@code Collectors.toList()} gives a mutable (قابل للتغيير بعد الإنشاء) one).</li>
 * </ul>
 */
public record Exercise2Page<T>(List<T> items, Optional<String> nextCursor) {
    public Exercise2Page {
        items = List.copyOf(items);
        Objects.requireNonNull(nextCursor);
    }

    public <R> Exercise2Page<R> map(Function<? super T, ? extends R> f) {
        return new Exercise2Page<>(items.stream().<R>map(f).toList(), nextCursor);
    }

    /**
     * Returns the page of items whose key is strictly greater than the cursor's key, in key order.
     *
     * @param all          the full (unsorted) collection
     * @param key          extracts a comparable key, e.g. a transaction id or timestamp+id
     * @param encode       turns a key into an opaque cursor string
     * @param decode       turns a cursor back into a key
     * @param cursor       empty for the first page
     * @param size         page size, at least 1
     */
    public static <T, K extends Comparable<? super K>> Exercise2Page<T> paginate(
            List<? extends T> all, Function<? super T, ? extends K> key, Function<? super K, String> encode,
            Function<String, ? extends K> decode, Optional<String> cursor, int size) {
        if (size < 1) throw new IllegalArgumentException("size must be >= 1");
        Optional<K> after = cursor.map(decode);
        List<T> sorted = all.stream()
                .filter(t -> after.isEmpty() || key.apply(t).compareTo(after.get()) > 0)
                .sorted(Comparator.comparing(key))
                .<T>map(t -> t)
                .toList();
        List<T> page = sorted.subList(0, Math.min(size, sorted.size()));
        Optional<String> next = sorted.size() > size ? Optional.of(encode.apply(key.apply(page.get(page.size() - 1)))) : Optional.empty();
        return new Exercise2Page<>(page, next);
    }
}
