package module01.p08_ddd;

import java.util.Objects;

/**
 * Identity of an operator (maker or checker). Validated at construction so it can never be blank.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code isBlank()} / {@code strip()} (Java 11): empty-or-whitespace check / Unicode-aware {@code trim()}.</li>
 * </ul>
 */
public record UserId(String value) {
    public UserId {
        Objects.requireNonNull(value, "value");
        if (value.isBlank()) throw new IllegalArgumentException("user id must not be blank");
    }
}
