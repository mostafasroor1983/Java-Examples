package module05.p01_classes;

import java.util.Objects;
import java.util.UUID;

/**
 * Phantom type (نوع شبحي: للتمييز وقت الترجمة فقط) parameter: T is never used in a field, it exists only so that
 * TypedId<Account> and TypedId<Wallet> are different compile-time types.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code UUID.randomUUID()}: random 128-bit id ({@code nameUUIDFromBytes}: deterministic (حتمي: النتيجة والترتيب نفسهما في كل تشغيل) from input).</li>
 * </ul>
 */
public final class TypedId<T> {
    private final UUID value;

    private TypedId(UUID value) {
        this.value = Objects.requireNonNull(value);
    }

    public static <T> TypedId<T> of(UUID value) {
        return new TypedId<>(value);
    }

    public static <T> TypedId<T> random() {
        return new TypedId<>(UUID.randomUUID());
    }

    public UUID value() {
        return value;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof TypedId && value.equals(((TypedId<?>) o).value);
    }

    @Override
    public int hashCode() {
        return value.hashCode();
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
