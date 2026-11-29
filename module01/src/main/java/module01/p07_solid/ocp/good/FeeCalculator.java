package module01.p07_solid.ocp.good;

import java.math.BigDecimal;
import java.util.List;

/** GOOD: new fee types are new classes; this calculator never changes.
 * Unknown types fail loudly.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code List.copyOf}/{@code Set.copyOf}/{@code Map.copyOf}: immutable (غير قابل للتغيير بعد الإنشاء) copies; reject {@code null}s.</li>
 *   <li>{@code orElseThrow()}: the value, or {@code NoSuchElementException} (or your exception) if empty.</li>
 * </ul>
 */
public final class FeeCalculator {
    private final List<FeePolicy> policies;

    public FeeCalculator(List<FeePolicy> policies) {
        this.policies = List.copyOf(policies);
    }

    public BigDecimal fee(String type, BigDecimal amount) {
        return policies.stream()
                .filter(p -> p.supports(type))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("no fee policy for " + type))
                .fee(amount);
    }



    // This is better with open-close and polymorphism (تعدد الأشكال: الاستدعاء نفسه بسلوك مختلف حسب النوع) principles.
    public BigDecimal fee(FeePolicy policy, BigDecimal amount) {
        return policy.fee(amount);
    }

}
