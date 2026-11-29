package module01.p06_composition;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Composition (التركيب: بناء الكائن من كائنات أخرى) over inheritance (الوراثة من صنف أب): the engine HAS-A list of checks.
 * Adding a rule means adding an object, not a subclass.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code List.copyOf}/{@code Set.copyOf}/{@code Map.copyOf}: immutable (غير قابل للتغيير بعد الإنشاء) copies; reject {@code null}s.</li>
 * </ul>
 */
public final class FraudEngine {
    private final List<FraudCheck> checks;

    public FraudEngine(List<FraudCheck> checks) {
        this.checks = List.copyOf(Objects.requireNonNull(checks, "checks"));
    }

    public FraudDecision evaluate(String customerId,String merchantId, BigDecimal amount, String country) {
        List<String> reasons = new ArrayList<>();
        for (FraudCheck check : checks) {
            String reason = check.reject(customerId, merchantId, amount, country);
            if (reason != null) {
                reasons.add(reason);
            }
        }
        return new FraudDecision(reasons.isEmpty(), List.copyOf(reasons));
    }

    public record FraudDecision(boolean approved, List<String> reasons) {
    }
}
