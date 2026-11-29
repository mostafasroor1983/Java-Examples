package com.revolut.interview.p01_bank;

import java.util.Objects;
/**
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code isBlank()} / {@code strip()} (Java 11): empty-or-whitespace check / Unicode-aware {@code trim()}.</li>
 * </ul>
 */

public record AccountId(String value) {
    public AccountId {
        Objects.requireNonNull(value);
        if (value.isBlank()) throw new IllegalArgumentException("account id must not be blank");
    }
}
