package module01.p11_exercise2;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Context of the Strategy pattern: holds a strategy and applies tier-based discounts.
 * PREMIUM customers get a 50% discount on the computed fee.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code setScale(n, RoundingMode)}: fix the number of decimals; without a rounding mode (طريقة التقريب) it throws if digits would be lost.</li>
 *   <li>{@code signum()}: -1, 0 or 1; the clean test for negative / zero / positive amounts.</li>
 *   <li>{@code getOrDefault(k, d)}: the value, or {@code d} for a missing key (does not store {@code d}).</li>
 *   <li>{@code List.of}/{@code Set.of}/{@code Map.of}: immutable (غير قابل للتغيير بعد الإنشاء); no {@code null}s; {@code Set.of}/{@code Map.of} reject duplicates and have no fixed order.</li>
 * </ul>
 */
public final class CardFeeContext {
    final Map<CustomerTier, BigDecimal> map = Map.of(CustomerTier.PLUS, new BigDecimal("1.00"),
            CustomerTier.PREMIUM, new BigDecimal("0.50"), CustomerTier.STANDARD, new BigDecimal("1.00"));
    private FeeStrategy strategy;

    public CardFeeContext(FeeStrategy strategy) {
        this.strategy = Objects.requireNonNull(strategy, "strategy");
    }

    public void setStrategy(FeeStrategy strategy) {
        this.strategy = Objects.requireNonNull(strategy, "strategy");
    }

    public BigDecimal calculateFee(BigDecimal amount, CustomerTier tier) {
        if (amount == null || amount.signum() < 0) {
            throw new IllegalArgumentException("amount must be >= 0");
        }
        Objects.requireNonNull(tier, "tier");
        BigDecimal fee = strategy.fee(amount);
        fee = fee.multiply(map.getOrDefault(tier, new BigDecimal("0.30")));
        return fee.setScale(2, RoundingMode.HALF_UP);
    }
}
