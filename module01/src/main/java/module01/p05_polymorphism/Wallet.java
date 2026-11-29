package module01.p05_polymorphism;

import java.math.BigDecimal;
/**
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code setScale(n, RoundingMode)}: fix the number of decimals; without a rounding mode (طريقة التقريب) it throws if digits would be lost.</li>
 * </ul>
 */

public record Wallet(String walletId) implements PaymentMethod {
    @Override
    public BigDecimal fee(BigDecimal amount) {
        return BigDecimal.ZERO.setScale(2);
    }

    @Override
    public String describe() {
        return "wallet " + walletId;
    }
}
