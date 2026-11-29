package module02.p12_practice;

import java.util.Locale;
import java.util.Objects;

/**
 * Exercise 1 (value object (كائن قيمة: يُعرَّف بقيمته لا بهويته) + equals/hashCode + normalisation) - BIC (رمز تعريف البنك، رمز SWIFT) / SWIFT code. Reference solution.
 *
 * <p>A BIC is 8 or 11 characters: bank (4 letters), country (2 letters), location (2 alphanumerics), optional branch (3
 * alphanumerics). An 8-character BIC means the primary office, which is the same as branch {@code XXX}:
 * {@code DEUTDEFF} and {@code DEUTDEFFXXX} identify the SAME institution. If you compare raw strings, a payment
 * screening list keyed by BIC misses one of the two spellings. The fix is to normalise once in the constructor; then
 * the record's generated equals/hashCode are automatically consistent with the domain meaning.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code isBlank()} / {@code strip()} (Java 11): empty-or-whitespace check / Unicode-aware {@code trim()}.</li>
 * </ul>
 */
public record Exercise1Bic(String value) {
    public Exercise1Bic {
        Objects.requireNonNull(value, "value");
        String v = value.strip().replace(" ", "").toUpperCase(Locale.ROOT);
        if (!v.matches("[A-Z]{4}[A-Z]{2}[A-Z0-9]{2}([A-Z0-9]{3})?")) {
            throw new IllegalArgumentException("invalid BIC"); // input not echoed: may be pasted personal data
        }
        value = v.length() == 8 ? v + "XXX" : v; // canonical 11-character form
    }

    public String bankCode() {
        return value.substring(0, 4);
    }

    public String countryCode() {
        return value.substring(4, 6);
    }

    public boolean isPrimaryOffice() {
        return value.endsWith("XXX");
    }

    /** Short form for display: 8 characters for primary offices. */
    @Override
    public String toString() {
        return isPrimaryOffice() ? value.substring(0, 8) : value;
    }
}
