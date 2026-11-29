package module02.p12_practice;

import java.util.Locale;
import java.util.Objects;
/**
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code isBlank()} / {@code strip()} (Java 11): empty-or-whitespace check / Unicode-aware {@code trim()}.</li>
 * </ul>
 */

public record Exercise1BicV2(String bic) {

    public Exercise1BicV2 {
        Objects.requireNonNull(bic, "bic");
        bic = bic.strip().replace(" ", "").toUpperCase(Locale.ROOT);
        if (bic.length() > 8 && bic.substring(8, bic.length()).equals("XXX")) {
            bic = bic.substring(0, 8);
        }
        if (bic.length() != 8 && bic.length() != 11)
            throw new IllegalArgumentException("BIC should be 8 or 11.");
    }

    public String countryCode() {
        return bic.substring(0, 2);
    }

    public boolean isPrimaryOffice() {
        return bic.length() == 8;
    }

    @Override
    public String toString() {
        return bic;
    }
}
