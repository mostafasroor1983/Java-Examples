package module01.p06_composition;

import java.math.BigDecimal;
import java.util.Set;

/**
 * Reusable rule factories; each is small, testable and combinable.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code BigDecimal.compareTo}: compares the value; {@code equals} also compares the scale ({@code 2.0} is not equal to {@code 2.00}).</li>
 *   <li>{@code List.copyOf}/{@code Set.copyOf}/{@code Map.copyOf}: immutable (غير قابل للتغيير بعد الإنشاء) copies; reject {@code null}s.</li>
 * </ul>
 */
public final class StandardChecks {
    private StandardChecks() {}

    public static FraudCheck amountAbove(BigDecimal limit) {
        return (customer, merchant, amount, country) ->
                amount.compareTo(limit) > 0 ? "amount " + amount + " exceeds limit " + limit : null;
    }

    public static FraudCheck blockedCountries(Set<String> blocked) {
        Set<String> copy = Set.copyOf(blocked);
        return (customer, merchant,amount, country) ->
                copy.contains(country) ? "country " + country + " is blocked" : null;
    }

    public static FraudCheck blockedCustomers(Set<String> blocked) {
        Set<String> copy = Set.copyOf(blocked);
        return (customer, merchant,amount, country) ->
                copy.contains(customer) ? "customer " + customer + " is blocked" : null;
    }


    public static FraudCheck blockedMerchants(Set<String> blocked) {
        Set<String> copy = Set.copyOf(blocked);
        return (customer, merchant, amount, country) ->
                copy.contains(merchant) ? "merchant " + merchant + " is blocked" : null;
    }

}
