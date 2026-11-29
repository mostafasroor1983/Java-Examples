package module05.p06_repository;

import java.util.Objects;
/**
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code isBlank()} / {@code strip()} (Java 11): empty-or-whitespace check / Unicode-aware {@code trim()}.</li>
 * </ul>
 */

public record PaymentId(String value) {
    public PaymentId {
        Objects.requireNonNull(value);
        if (value.isBlank()) throw new IllegalArgumentException("blank id");
    }
}
